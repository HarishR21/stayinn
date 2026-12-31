import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../api';
import { GuestAccess, guestGuard, visitorGuard } from '../../core/guest-access';
import Login from './login';
import Register from './register';
import Profile from './profile';

describe('Account flows', () => {
  const future = (s:number) => new Date(Date.now()+s*1000).toISOString();
  const info = () => ({role:'GUEST',status:'ACTIVE',idleMinutes:30,expiresAt:future(86400)});
  const challenge = () => ({challengeId:'login',registrationId:'register',resendAt:future(60),
    expiresAt:future(300),registrationExpiresAt:future(900)});
  const failed = (status:number) => throwError(() => ({status,error:{detail:'Try again'}}));
  function setup() {
    const api = {
      csrf:vi.fn(()=>of({})), currentSession:vi.fn().mockReturnValue(of(info())),
      signIn:vi.fn().mockReturnValue(of(info())), requestLoginCode:vi.fn(()=>of(challenge())),
      verifyLoginCode:vi.fn(()=>of(info())), signOut:vi.fn().mockReturnValue(of(null)),
      registerGuest:vi.fn().mockReturnValue(of(challenge())), resendCode:vi.fn(()=>of(challenge())),
      verifyGuest:vi.fn(()=>of(info())), myProfile:vi.fn().mockReturnValue(of({fullName:'Guest'}))
    };
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:AuthService,useValue:api}]});
    const navigate = vi.spyOn(TestBed.inject(Router),'navigateByUrl').mockResolvedValue(true);
    const access = TestBed.inject(GuestAccess);
    return {api,navigate,access};
  }

  beforeEach(() => { vi.useFakeTimers(); });
  afterEach(() => { vi.useRealTimers(); });

  it('validates credentials and displays a safe failure before retry', async () => {
    const {api,navigate} = setup();
    const login = TestBed.createComponent(Login).componentInstance;
    await login.submit();
    login.email.setValue('guest@example.test');
    await login.submit();
    expect(api.signIn).not.toHaveBeenCalled();
    login.password.setValue(crypto.randomUUID());
    api.signIn.mockReturnValueOnce(failed(401));
    await login.submit();
    expect(login.error()).toBe('Try again');
    await login.submit();
    expect(login.password.value).toBe('');
    expect(navigate).toHaveBeenCalledWith('/',{replaceUrl:true});
  });

  it('enforces resend and expiry timers and resets codes when switching methods',async () => {
    const {api,navigate,access} = setup();
    const login = TestBed.createComponent(Login).componentInstance;
    login.email.setValue('guest@example.test');
    login.select(true);
    await login.submit();
    await login.submit(true);
    expect(api.requestLoginCode).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(300000);
    login.code.setValue('123456');
    await login.submit();
    expect(api.verifyLoginCode).not.toHaveBeenCalled();
    await login.submit(true);
    expect(login.code.value).toBe('');
    login.code.setValue('001234');
    await login.submit();
    expect(api.verifyLoginCode).toHaveBeenCalledWith('login',{code:'001234'});
    expect(navigate).toHaveBeenCalledWith('/',{replaceUrl:true});
    expect(access.session()?.role).toBe('GUEST');
    login.select(false);
    expect(login.challenge()).toBeNull();
  });

  it('replaces a registration code, verifies once and supports starting again',async () => {
    const {api,navigate,access} = setup();
    const register = TestBed.createComponent(Register).componentInstance;
    const password = crypto.randomUUID();
    const input = {fullName:'Test',email:'guest@example.test',mobile:'0123456789',password,confirmPassword:password};
    api.registerGuest.mockReturnValueOnce(failed(409));
    await register.register(input);
    expect(register.error()).toBe('Try again');
    await register.register(input);
    vi.advanceTimersByTime(60000);
    expect(register.cooldown()).toBe(0);
    await register.resend();
    expect(api.resendCode).toHaveBeenCalledWith('register');
    register.code.setValue('012345');
    await register.verify();
    expect(api.verifyGuest).toHaveBeenCalledOnce();
    expect(navigate).toHaveBeenCalledWith('/',{replaceUrl:true});
    expect(access.session()?.role).toBe('GUEST');
    vi.advanceTimersByTime(900000);
    expect(register.expired()).toBe(true);
    register.restart();
    expect(register.challenge()).toBeNull();
  });

  it('warns before idle expiry and explicitly continues the session',async () => {
    const {access,api,navigate} = setup();
    await access.refresh();
    vi.advanceTimersByTime(28*60000);
    expect(access.warning()).toBe(true);
    expect(access.canContinue()).toBe(true);
    await access.continueSession();
    expect(api.currentSession).toHaveBeenCalledTimes(2);
    expect(access.warning()).toBe(false);
    vi.advanceTimersByTime(30*60000);
    expect(access.signedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith('/login?expired=1',{replaceUrl:true});
  });

  it('never extends the absolute deadline',async () => {
    const {access,api} = setup();
    api.currentSession.mockReturnValue(of({...info(),expiresAt:future(120)}));
    await access.refresh();
    vi.advanceTimersByTime(1);
    expect(access.warning()).toBe(true);
    expect(access.canContinue()).toBe(false);
    await access.continueSession();
    vi.advanceTimersByTime(120000);
    expect(access.signedIn()).toBe(false);
  });

  it('guards protected and public routes using the live account state',async () => {
    const {api} = setup();
    expect(await TestBed.runInInjectionContext(guestGuard)).toBe(true);
    expect(String(await TestBed.runInInjectionContext(visitorGuard))).toBe('/');
    api.currentSession.mockReturnValueOnce(failed(401));
    expect(String(await TestBed.runInInjectionContext(guestGuard))).toBe('/login?expired=1');
    api.currentSession.mockReturnValue(of({...info(),status:'DEACTIVATED'}));
    expect(await TestBed.runInInjectionContext(visitorGuard)).toBe(true);
  });

  it('does not load a profile for a restricted partner',async () => {
    const {access,api} = setup();
    api.currentSession.mockReturnValue(of({...info(),role:'PARTNER',status:'REJECTED'}));
    await access.refresh();
    const fixture = TestBed.createComponent(Profile);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Application rejected');
    expect(api.myProfile).not.toHaveBeenCalled();
  });

  it('allows retries on profile and sign-out errors and clears personal data on logout',async () => {
    const {api,access,navigate} = setup();
    await access.refresh();
    api.myProfile.mockReturnValueOnce(failed(503));
    const fixture = TestBed.createComponent(Profile);
    const profile = fixture.componentInstance;
    await Promise.resolve();
    expect(profile.error()).toContain('Unable');
    await profile.load();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Guest');
    expect(profile.profile()?.fullName).toBe('Guest');
    api.signOut.mockReturnValueOnce(failed(503));
    await profile.signOut();
    expect(profile.error()).toContain('failed');
    await profile.signOut();
    expect(profile.profile()).toBeNull();
    expect(access.signedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith('/',{replaceUrl:true});
  });
});
