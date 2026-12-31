import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AdministrationService, AuthService } from '../../api';
import { GuestAccess, adminGuard } from '../../core/guest-access';
import Accounts from './accounts';
import ActivateAdmin from './activate-admin';
import { Deactivate } from './deactivate';

describe('Account administration',()=>{
  const row = {id:'member',fullName:'New guest',email:'guest@example.test',role:'GUEST',status:'ACTIVE'};
  const token = 'x'.repeat(43);
  const input = {currentPassword:'',next:{password:'Test-Password1',confirmPassword:'Test-Password1'}};
  const failure = (status:number,code='INVALID')=>throwError(()=>({status,error:{detail:'Retry later',code}}));
  function setup() {
    const api = {
      listAccounts:vi.fn().mockReturnValue(of({items:[row],page:0,size:10,totalElements:1})),
      inviteAdmin:vi.fn().mockReturnValue(of(null)),
      activateAdmin:vi.fn().mockReturnValue(of(null)),
      deactivateAccount:vi.fn().mockReturnValue(of(null)),
      reactivateAccount:vi.fn().mockReturnValue(of(null))
    };
    const access = {clear:vi.fn(),expire:vi.fn(),refresh:vi.fn().mockResolvedValue(false),session:vi.fn()};
    TestBed.configureTestingModule({providers:[
      provideRouter([]),{provide:AuthService,useValue:{csrf:()=>of({})}},
      {provide:AdministrationService,useValue:api},{provide:GuestAccess,useValue:access},
      {provide:ActivatedRoute,useValue:{snapshot:{fragment:token}}}
    ]});
    const navigate = vi.spyOn(TestBed.inject(Router),'navigateByUrl').mockResolvedValue(true);
    return {api,access,navigate};
  }

  it('guards the directory using the refreshed role',async ()=>{
    const {access} = setup();
    const check = ()=>TestBed.runInInjectionContext(()=>adminGuard());
    expect((await check()).toString()).toBe('/login');
    access.refresh.mockResolvedValue(true);
    access.session.mockReturnValue({role:'PARTNER'});
    expect((await check()).toString()).toBe('/profile');
    access.session.mockReturnValue({role:'ADMIN'});
    expect(await check()).toBe(true);
  });

  it('handles search, pagination, validation and confirmed actions',async ()=>{
    const {api,access} = setup();
    const fixture = TestBed.createComponent(Accounts);
    const view = fixture.componentInstance;
    await fixture.whenStable();
    fixture.detectChanges();
    const dialog = fixture.nativeElement.querySelector('dialog[aria-labelledby]');
    dialog.showModal = vi.fn();
    dialog.close = vi.fn();
    view.filters.patchValue({search:' guest ',size:25,role:'GUEST',status:'ACTIVE'});
    await view.load();
    expect(api.listAccounts).toHaveBeenLastCalledWith('guest','GUEST','ACTIVE',0,25);
    view.open(null);
    await view.submit();
    expect(api.inviteAdmin).not.toHaveBeenCalled();
    view.invitation.setValue({fullName:row.fullName,email:row.email});
    api.inviteAdmin.mockReturnValueOnce(failure(409));
    await view.submit();
    expect(view.dialogError()).toBe('Retry later');
    await view.submit();
    expect(view.message()).toContain('Invitation sent');
    view.open(row);
    fixture.detectChanges();
    await view.submit();
    expect(api.deactivateAccount).not.toHaveBeenCalled();
    view.reason.setValue(' Owner request ');
    view.result.set({page:1,items:[row]});
    await view.submit();
    expect(api.deactivateAccount).toHaveBeenCalledWith(row.id,{reason:'Owner request'});
    expect(api.listAccounts).toHaveBeenLastCalledWith('guest','GUEST','ACTIVE',0,25);
    view.open({...row,status:'DEACTIVATED'});
    await view.submit();
    expect(api.reactivateAccount).toHaveBeenCalledWith(row.id);
    api.listAccounts.mockReturnValueOnce(failure(500)).mockReturnValueOnce(failure(401));
    await view.load();
    expect(view.error()).toContain('Unable');
    await view.load();
    expect(access.expire).toHaveBeenCalled();
  });

  it('strips the invitation and validates mobile before activation',async ()=>{
    const {api,navigate} = setup();
    const fixture = TestBed.createComponent(ActivateAdmin);
    const view = fixture.componentInstance;
    fixture.detectChanges();
    expect(navigate).toHaveBeenCalledWith('/activate-admin',{replaceUrl:true});
    await view.activate(input);
    expect(api.activateAdmin).not.toHaveBeenCalled();
    view.mobile.setValue('0123456789');
    api.activateAdmin.mockReturnValueOnce(failure(503));
    await view.activate(input);
    expect(view.error()).toBe('Retry later');
    await view.activate(input);
    expect(api.activateAdmin).toHaveBeenCalledWith({token,mobile:'0123456789',next:input.next});
    expect(navigate).toHaveBeenCalledWith('/login?activated=1',{replaceUrl:true});
    await view.activate(input);
    expect(api.activateAdmin).toHaveBeenCalledTimes(2);
  });

  it('stops retries for an expired invitation',async ()=>{
    const {api} = setup();
    const fixture = TestBed.createComponent(ActivateAdmin);
    const view = fixture.componentInstance;
    view.mobile.setValue('0123456789');
    api.activateAdmin.mockReturnValueOnce(failure(400,'INVITATION_INVALID'));
    await view.activate(input);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Invitation unavailable');
    await view.activate(input);
    expect(api.activateAdmin).toHaveBeenCalledOnce();
  });

  it('requires a password and clears the session only on successful deactivation',async ()=>{
    const {api,access,navigate} = setup();
    const fixture = TestBed.createComponent(Deactivate);
    fixture.componentRef.setInput('id',row.id);
    fixture.detectChanges();
    const view = fixture.componentInstance;
    await view.confirm();
    expect(api.deactivateAccount).not.toHaveBeenCalled();
    api.deactivateAccount.mockReturnValueOnce(failure(400));
    view.password.setValue('incorrect');
    await view.confirm();
    expect(view.password.value).toBe('');
    expect(access.clear).not.toHaveBeenCalled();
    view.password.setValue(input.next.password);
    await view.confirm();
    expect(access.clear).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith('/login?deactivated=1',{replaceUrl:true});
  });
});
