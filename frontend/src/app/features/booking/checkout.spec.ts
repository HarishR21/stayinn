import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, BookingsService, Trip } from '../../api';
import { Checkout } from './checkout';

describe('Guest checkout',()=>{
  const stay={checkIn:'2027-01-01',checkOut:'2027-01-04',rooms:[{adults:1,children:1,roomTypeId:'type'}]};
  const quote={hotelId:'h',quoteId:'q',totalPrice:'123.20',gst:'13.20',rooms:[{name:'Suite'}]};
  async function setup(){
    const auth={myProfile:vi.fn().mockReturnValue(of({fullName:'Guest One',mobile:'+911234567890',email:'guest@example.test'})),
      csrf:vi.fn(()=>of({}))};
    const api={createBooking:vi.fn().mockReturnValue(of({bookingId:'book'}))};
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:AuthService,useValue:auth},
      {provide:BookingsService,useValue:api}]});
    const navigate=vi.spyOn(TestBed.inject(Router),'navigate').mockResolvedValue(true);
    const f=TestBed.createComponent(Checkout);
    f.componentRef.setInput('stay',stay);
    f.componentRef.setInput('quote',quote);
    f.detectChanges();
    const dialog=f.nativeElement.querySelector('dialog');
    dialog.showModal=vi.fn();
    dialog.close=vi.fn();
    const c=f.componentInstance;
    await c.open();
    f.detectChanges();
    return {api,auth,c,f,dialog,navigate};
  }

  it('prefills verified contact and requires consent and valid occupants',async()=>{
    const {c,api,f}=await setup();
    expect(c.form.controls.mobile.value).toBe('1234567890');
    expect(f.nativeElement.querySelector('input[readonly]').value).toBe('guest@example.test');
    await c.submit();
    c.form.patchValue({consent:true,occupants:'One\nTwo'});
    await c.submit();
    expect(api.createBooking).not.toHaveBeenCalled();
    c.form.patchValue({occupants:'Two',requests:'  Quiet  '});
    expect(c.details()).toEqual(expect.objectContaining({occupants:['Two'],requests:'Quiet',method:'PAY_AT_HOTEL'}));
  });

  it('labels the next payment step and keeps the deadline out of pay-at-hotel checkout',async()=>{
    const {c,f,dialog}=await setup();
    expect(dialog.textContent).not.toContain('10 minutes');
    const choices=dialog.querySelectorAll('input[type=radio]');
    expect(choices[0].checked).toBe(true);
    choices[1].click();
    f.detectChanges();
    expect(c.form.controls.online.value).toBe(true);
    expect(dialog.textContent).toContain('Continue to payment');
    expect(dialog.textContent).toContain('10 minutes');
    expect(dialog.textContent).toContain('No real money');
    expect(dialog.textContent).not.toMatch(/hold rooms|quote/i);
    choices[0].click();
    f.detectChanges();
    expect(dialog.textContent).toContain('Confirm booking');
  });

  it('reserves long stays online and supports a shorter online selection',async()=>{
    const {c,f}=await setup();
    c.form.patchValue({consent:true,online:true});
    expect(c.details()?.method).toBe('ONLINE');
    c.form.patchValue({online:false});
    f.componentRef.setInput('stay',{...stay,checkOut:'2027-01-05'});
    expect(c.details()?.method).toBe('ONLINE');
  });

  it('permits a fully discounted longer stay and handles profile failure',async()=>{
    const {c,f,auth}=await setup();
    f.componentRef.setInput('stay',{...stay,checkOut:'2027-01-05'});
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('10 minutes');
    f.componentRef.setInput('quote',{...quote,totalPrice:'0.00'});
    f.componentRef.setInput('coupon','FREE');
    f.detectChanges();
    c.form.patchValue({consent:true});
    expect(c.details()?.method).toBe('ZERO_DUE');
    expect(c.details()?.coupon).toBe('FREE');
    auth.myProfile.mockReturnValueOnce(throwError(()=>({status:503})));
    await c.open();
    expect(c.message()).toContain('profile');
  });

  it('retries the same submission key, blocks double clicks and navigates to confirmation',async()=>{
    const {api,c,navigate,dialog}=await setup();
    c.form.patchValue({consent:true});
    const pending=new Subject<Trip>();
    api.createBooking.mockReturnValueOnce(pending);
    const attempt=c.submit();
    await c.submit();
    expect(api.createBooking).toHaveBeenCalledTimes(1);
    pending.error({status:0});
    await attempt;
    expect(c.message()).toContain('Check My Trips');
    await c.submit();
    expect(api.createBooking.mock.calls[1][0]).toBe(api.createBooking.mock.calls[0][0]);
    expect(navigate).toHaveBeenCalledWith(['/my-trips','book']);
    expect(dialog.close).toHaveBeenCalled();
  });

  it('requires a fresh review after inventory, coupon or price conflicts',async()=>{
    const {c,api}=await setup();
    c.form.patchValue({consent:true});
    api.createBooking.mockReturnValueOnce(throwError(()=>({status:409,error:{detail:'Sold out'}})));
    await c.submit();
    await c.submit();
    expect(c.stale()).toBe(true);
    expect(c.message()).toBe('Sold out');
    expect(api.createBooking).toHaveBeenCalledTimes(1);
  });
});
