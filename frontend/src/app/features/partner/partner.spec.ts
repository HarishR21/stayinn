import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, HotelsService, PartnersService } from '../../api';
import { applicantGuard, GuestAccess, partnerGuard } from '../../core/guest-access';
import { GuestForm } from '../auth/guest-form';
import PartnerApplication from './application';
import PartnerQueue from './queue';
import Hotels from './hotels';

describe('Partner approval',()=>{
  const row={applicationId:'one',reviewStatus:'REJECTED',businessName:'Lake',fullName:'Owner',
    email:'partner@example.test',mobile:'+911234567890',rejectionReason:'Correct name'};
  const pending={...row,applicationId:'two',reviewStatus:'PENDING_APPROVAL'};
  const fail=(status:number)=>throwError(()=>({status,error:{detail:'Refresh the list'}}));
  function setup() {
    const api={
      myApplication:vi.fn().mockReturnValue(of(row)),
      resubmitApplication:vi.fn().mockReturnValue(of(pending)),
      partnerQueue:vi.fn().mockReturnValue(of({items:[{application:pending}],page:0,size:10,totalElements:1})),
      approvePartner:vi.fn().mockReturnValue(of(null)),rejectPartner:vi.fn().mockReturnValue(of(null))
    };
    const access={refresh:vi.fn().mockResolvedValue(false),restricted:vi.fn(),session:vi.fn(),expire:vi.fn(),clear:vi.fn()};
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:PartnersService,useValue:api},
      {provide:HotelsService,useValue:{listHotels:()=>of({items:[],totalElements:0})}},
      {provide:AuthService,useValue:{csrf:()=>of({}),signOut:()=>of(null)}},{provide:GuestAccess,useValue:access}]});
    const navigate=vi.spyOn(TestBed.inject(Router),'navigateByUrl').mockResolvedValue(true);
    return {api,access,navigate};
  }

  it('shows an empty portfolio and the hotel submission link',async()=>{
    setup();
    const fixture=TestBed.createComponent(Hotels);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No hotels yet');
    expect(fixture.nativeElement.querySelector('a[href="/partner/hotels/new"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('a[href="/profile"]')).toBeTruthy();
  });

  it('routes by fresh account state',async()=>{
    const {access}=setup();
    const check=(guard:typeof applicantGuard)=>TestBed.runInInjectionContext(()=>guard());
    expect((await check(partnerGuard)).toString()).toBe('/login');
    expect((await check(applicantGuard)).toString()).toBe('/login');
    access.refresh.mockResolvedValue(true);
    access.restricted.mockReturnValue(true);
    expect(await check(applicantGuard)).toBe(true);
    expect((await check(partnerGuard)).toString()).toBe('/partner/application');
    access.restricted.mockReturnValue(false);
    access.session.mockReturnValue({role:'GUEST'});
    expect((await check(partnerGuard)).toString()).toBe('/profile');
    expect((await check(applicantGuard)).toString()).toBe('/profile');
    access.session.mockReturnValue({role:'PARTNER'});
    expect(await check(partnerGuard)).toBe(true);
  });

  it('requires business details on Partner registration',()=>{
    setup();
    const fixture=TestBed.createComponent(GuestForm);
    fixture.componentRef.setInput('partner',true);
    fixture.detectChanges();
    const view=fixture.componentInstance;
    const emit=vi.spyOn(view.submitted,'emit');
    const password=crypto.randomUUID()+'Aa1!';
    view.form.setValue({fullName:'Owner',email:row.email,mobile:'0123456789',password,confirmPassword:password});
    view.business.setValue('   ');
    view.submit();
    expect(emit).not.toHaveBeenCalled();
    view.business.setValue(' Lake ');
    view.submit();
    expect(emit).toHaveBeenCalledWith({...view.form.getRawValue(),businessName:'Lake',registrationType:'PARTNER'});
  });

  it('binds corrections to the current revision and preserves edits on refresh',async()=>{
    const {api,access,navigate}=setup();
    const fixture=TestBed.createComponent(PartnerApplication);
    const view=fixture.componentInstance;
    await fixture.whenStable();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Correct name');
    view.form.patchValue({businessName:'  ',mobile:'3'});
    await view.save();
    expect(api.resubmitApplication).not.toHaveBeenCalled();
    view.form.patchValue({businessName:'Updated',mobile:'0123456789'});
    await view.load();
    api.resubmitApplication.mockReturnValueOnce(fail(409));
    await view.save();
    expect(view.error()).toContain('Refresh');
    await view.save();
    expect(api.resubmitApplication).toHaveBeenCalledWith({applicationId:'one',businessName:'Updated',fullName:'Owner',mobile:'0123456789'});
    expect(view.item()).toEqual(pending);
    api.myApplication.mockReturnValueOnce(fail(401));
    await view.load();
    expect(access.expire).toHaveBeenCalled();
    await view.logout();
    expect(navigate).toHaveBeenCalledWith('/',{replaceUrl:true});
  });

  it('validates decisions, pages applied filters and handles conflicting reviews',async()=>{
    const {api,access}=setup();
    const fixture=TestBed.createComponent(PartnerQueue);
    const view=fixture.componentInstance;
    await fixture.whenStable();
    fixture.detectChanges();
    const dialog=fixture.nativeElement.querySelector('dialog[aria-labelledby]');
    dialog.showModal=vi.fn();
    dialog.close=vi.fn();
    view.filters.patchValue({search:' Lake ',size:25});
    await view.load();
    view.filters.patchValue({search:'not applied'});
    await view.load(1,false);
    expect(api.partnerQueue).toHaveBeenLastCalledWith('PENDING_APPROVAL','Lake',1,25);
    view.open(pending,true);
    view.reason.setValue('  no  ');
    await view.decide();
    expect(api.rejectPartner).not.toHaveBeenCalled();
    view.reason.setValue(' Correct name ');
    await view.decide();
    expect(api.rejectPartner).toHaveBeenCalledWith('two',{reason:'Correct name'});
    view.open(pending,false);
    api.approvePartner.mockReturnValueOnce(fail(409));
    await view.decide();
    expect(view.error()).toContain('Refresh');
    view.open(pending,false);
    await view.decide();
    expect(view.notice()).toContain('approved');
    api.partnerQueue.mockReturnValueOnce(fail(500));
    await view.load();
    expect(view.result()).toBeNull();
    api.partnerQueue.mockReturnValueOnce(fail(403));
    await view.load();
    expect(access.expire).toHaveBeenCalled();
  });
});
