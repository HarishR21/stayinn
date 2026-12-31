import { TestBed } from '@angular/core/testing';
import { convertToParamMap, ActivatedRoute, provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import Profile from './profile';
import Recovery from './recovery';
import { PasswordForm } from './password-form';

describe('Account recovery', () => {
  const password = crypto.randomUUID()+'Aa1!';
  const input = {currentPassword:crypto.randomUUID(),next:{password,confirmPassword:password}};
  const profile = {fullName:'Guest',mobile:'+910123456789',email:'guest@example.test'};
  const error = (status:number,code='INVALID') => throwError(()=>({status,error:{code,detail:'Please retry'}}));

  function setup(fragment:string|null = null) {
    const api = {
      currentSession:vi.fn().mockReturnValue(error(401)),
      csrf:vi.fn(()=>of({})), myProfile:vi.fn(()=>of(profile)),
      updateProfile:vi.fn().mockReturnValue(of({...profile,fullName:'New name'})),
      changePassword:vi.fn().mockReturnValue(of(null)),
      requestPasswordReset:vi.fn().mockReturnValue(of(null)),
      completePasswordReset:vi.fn().mockReturnValue(of(null))
    };
    TestBed.configureTestingModule({providers:[
      provideRouter([]), {provide:AuthService,useValue:api},
      {provide:ActivatedRoute,useValue:{snapshot:{queryParamMap:convertToParamMap({}),routeConfig:{path:fragment ? 'reset-password':'forgot-password'},fragment}}}
    ]});
    const navigate = vi.spyOn(TestBed.inject(Router),'navigateByUrl').mockResolvedValue(true);
    const access = TestBed.inject(GuestAccess);
    access.session.set({role:'GUEST',status:'ACTIVE'});
    return {api,navigate,access};
  }

  it('requires a current password for changes and matching strong new passwords',()=>{
    const fixture = TestBed.createComponent(PasswordForm);
    fixture.detectChanges();
    const form = fixture.componentInstance;
    const save = vi.fn();
    form.saved.subscribe(save);
    form.submit();
    form.form.patchValue({currentPassword:input.currentPassword,password:'weak'});
    form.submit();
    form.form.patchValue({password});
    form.submit();
    expect(save).not.toHaveBeenCalled();
    form.form.patchValue({confirmPassword:password});
    form.submit();
    expect(save).toHaveBeenCalledWith(input);
    const reset = TestBed.createComponent(PasswordForm);
    reset.componentRef.setInput('reset',true);
    reset.detectChanges();
    expect(reset.nativeElement.querySelector('#current')).toBeNull();
    reset.componentInstance.saved.subscribe(save);
    reset.componentInstance.form.patchValue(input.next);
    reset.componentInstance.submit();
    expect(save).toHaveBeenLastCalledWith({currentPassword:'',next:input.next});
  });

  it.each(['GUEST','PARTNER','ADMIN'] as const)('offers profile actions for %s with role-specific deactivation',async role=>{
    const {access} = setup();
    access.session.set({role,status:'ACTIVE'});
    const fixture = TestBed.createComponent(Profile);
    await fixture.componentInstance.load();
    fixture.componentInstance.profile.set({...profile,id:'123'});
    fixture.detectChanges();
    const root = fixture.nativeElement;
    expect(root.querySelectorAll('button[aria-haspopup="dialog"]').length).toBe(role==='ADMIN' ? 2 : 3);
    expect(!!root.querySelector('section.deactivation')).toBe(role!=='ADMIN');
  });

  it('cancels edits, preserves the form on error, then saves only permitted fields',async ()=>{
    const {api} = setup();
    const fixture = TestBed.createComponent(Profile);
    const view = fixture.componentInstance;
    await view.load();
    fixture.detectChanges();
    const dialog = fixture.nativeElement.querySelector('dialog[aria-labelledby="editor-title"]');
    dialog.showModal = vi.fn();
    view.edit();
    fixture.detectChanges();
    expect(dialog.showModal).toHaveBeenCalledOnce();
    expect(view.details.value.mobile).toBe('0123456789');
    view.details.patchValue({mobile:'1'});
    await view.save();
    expect(api.updateProfile).not.toHaveBeenCalled();
    view.cancel();
    view.edit();
    view.details.patchValue({fullName:'New name'});
    api.updateProfile.mockReturnValueOnce(error(500));
    await view.save();
    expect(view.editing()).toBe(true);
    await view.save();
    expect(api.updateProfile).toHaveBeenCalledWith({fullName:'New name',mobile:'0123456789'});
    expect(view.profile()?.fullName).toBe('New name');
    expect(view.editing()).toBe(false);
  });

  it('only clears the profile after a successful change',async ()=>{
    const {api,navigate,access} = setup();
    const fixture = TestBed.createComponent(Profile);
    const view = fixture.componentInstance;
    await view.load();
    fixture.detectChanges();
    const dialog = fixture.nativeElement.querySelector('dialog[aria-labelledby="editor-title"]');
    dialog.showModal = vi.fn();
    view.toggleChange(true);
    fixture.detectChanges();
    expect(dialog.showModal).toHaveBeenCalledOnce();
    api.changePassword.mockReturnValueOnce(error(400));
    await view.change(input);
    expect(view.error()).toBe('Please retry');
    expect(access.signedIn()).toBe(true);
    await view.change(input);
    expect(access.signedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith('/login?changed=1',{replaceUrl:true});
  });

  it('requires valid email, handles throttling and confirms a request',async ()=>{
    const {api} = setup();
    const fixture = TestBed.createComponent(Recovery);
    fixture.detectChanges();
    const view = fixture.componentInstance;
    await view.request();
    expect(api.requestPasswordReset).not.toHaveBeenCalled();
    view.email.setValue(profile.email);
    api.requestPasswordReset.mockReturnValueOnce(error(429));
    await view.request();
    expect(view.error()).toContain('wait');
    await view.request();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=status]').textContent).toContain('If an account exists');
    expect(view.sent()).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('try again after 60 seconds');
    expect(fixture.nativeElement.textContent).not.toContain('has been sent');
  });

  it('removes the link fragment and only sends the token in the request body',async ()=>{
    const token = 'a'.repeat(43);
    const {api,navigate} = setup(token);
    const fixture = TestBed.createComponent(Recovery);
    fixture.detectChanges();
    const view = fixture.componentInstance;
    expect(navigate).toHaveBeenCalledWith('/reset-password',{replaceUrl:true});
    api.completePasswordReset.mockReturnValueOnce(error(400,'PASSWORD_REUSED'));
    await view.complete(input);
    expect(view.error()).toBe('Please retry');
    await view.complete(input);
    expect(api.completePasswordReset).toHaveBeenCalledWith({token,next:input.next});
    expect(navigate).toHaveBeenCalledWith('/login?changed=1',{replaceUrl:true});
  });

  it('keeps a different signed-in account and confirms the reset without redirecting',async ()=>{
    const {api,navigate,access} = setup('a'.repeat(43));
    api.currentSession.mockReturnValue(of({role:'PARTNER',status:'ACTIVE',idleMinutes:30,
      expiresAt:new Date(Date.now()+3600000).toISOString()}));
    const fixture = TestBed.createComponent(Recovery);
    fixture.detectChanges();
    await fixture.componentInstance.complete(input);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=status]').textContent).toContain('different account');
    expect(fixture.nativeElement.querySelector('a').getAttribute('href')).toBe('/profile');
    expect(fixture.nativeElement.querySelector('password-form')).toBeNull();
    expect(access.session()?.role).toBe('PARTNER');
    expect(navigate).toHaveBeenCalledTimes(1);
    await fixture.componentInstance.complete(input);
    expect(api.completePasswordReset).toHaveBeenCalledOnce();
  });

  it('stops submission of expired or invalid links',async ()=>{
    const {api} = setup('a'.repeat(43));
    const fixture = TestBed.createComponent(Recovery);
    fixture.detectChanges();
    const view = fixture.componentInstance;
    api.completePasswordReset.mockReturnValueOnce(error(400,'RESET_INVALID'));
    await view.complete(input);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('invalid or expired');
    expect(view.invalid()).toBe(true);
    await view.complete(input);
    expect(api.completePasswordReset).toHaveBeenCalledOnce();
  });
});
