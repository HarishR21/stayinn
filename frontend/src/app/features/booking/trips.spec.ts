import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, BookingsService } from '../../api';
import Trips from './trips';
import { MoveDates } from './move-dates';
import TripDetail from './detail';

describe('My Trips',()=>{
  const trip={bookingId:'a',bookingReference:'STY-DEMO',hotelName:'Bay',state:'CONFIRMED',canCancel:true,
    totalPrice:'5000.00',amountDue:'5000.00',quote:{rooms:[]}};
  function setup(){
    const api={paymentHistory:vi.fn().mockReturnValue(of([])),getBooking:vi.fn().mockReturnValue(of(trip)),listBookings:vi.fn().mockReturnValue(of({
        items:[trip],page:0,size:10,totalElements:12})),
      previewCancellation:vi.fn().mockReturnValue(of({previewId:'p',retained:'2500.00',refund:'0.00',amountDue:'2500.00'})),
      cancelBooking:vi.fn().mockReturnValue(of({...trip,state:'CANCELLED',canCancel:false,amountDue:'2500.00'}))};
    const snapshot={paramMap:convertToParamMap({id:'a'}),queryParamMap:convertToParamMap({group:'OTHERS'})};
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:ActivatedRoute,useValue:{snapshot}},
      {provide:AuthService,useValue:{csrf:()=>of({})}},{provide:BookingsService,useValue:api}]});
    return api;
  }

  it('keeps feedback on failure and publishes only once for an eligible trip',async()=>{
    const api=setup();
    const publishReview=vi.fn().mockReturnValueOnce(throwError(()=>({status:503}))).mockReturnValue(of(null));
    Object.assign(api,{publishReview});
    api.getBooking.mockReturnValue(of({...trip,state:'CHECKED_OUT',canReview:true,canCancel:false}));
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    f.detectChanges();
    const c=f.componentInstance;
    await c.publish();
    c.rating.set(5);
    c.feedback.set('🌟'.repeat(1001));
    await c.publish();
    expect(publishReview).not.toHaveBeenCalled();
    c.feedback.set('🌟'.repeat(1000));
    await c.publish();
    expect(c.reviewError()).toBeTruthy();
    expect(c.length()).toBe(1000);
    await Promise.all([c.publish(),c.publish()]);
    expect(publishReview).toHaveBeenCalledTimes(2);
    expect(publishReview).toHaveBeenCalledWith('a',{rating:5,text:'🌟'.repeat(1000)});
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Your review is published');
    expect(f.nativeElement.querySelector('textarea')).toBeNull();
  });

  it('reloads eligibility after another tab publishes a rating-only review',async()=>{
    const api=setup();
    const publishReview=vi.fn().mockReturnValue(throwError(()=>({status:409})));
    Object.assign(api,{publishReview});
    const completed={...trip,state:'CHECKED_OUT',canCancel:false};
    api.getBooking.mockReturnValueOnce(of({...completed,canReview:true})).mockReturnValue(of({...completed,canReview:false}));
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    f.componentInstance.rating.set(1);
    await f.componentInstance.publish();
    expect(publishReview).toHaveBeenCalledWith('a',{rating:1,text:undefined});
    expect(f.componentInstance.trip()?.canReview).toBe(false);
  });

  it('derives checkout across leap day, clears stale consent and accepts a fresh price',async()=>{
    const api=setup();
    const previewMove=vi.fn().mockReturnValue(of({previewId:'p',plan:{oldDiscount:'50.00',newDiscount:'0.00',
      coupon:'SAVE',replacement:{totalPrice:'3500.00'},refund:'1500.00',topUp:'0.00'}}));
    const changeDates=vi.fn().mockReturnValueOnce(throwError(()=>({status:409}))).mockReturnValue(of(trip));
    Object.assign(api,{previewMove,changeDates});
    const f=TestBed.createComponent(MoveDates);
    f.componentRef.setInput('trip',{...trip,checkIn:'2028-02-01',checkOut:'2028-02-03'});
    f.detectChanges();
    const c=f.componentInstance;
    const modal=f.nativeElement.querySelector('dialog');
    modal.showModal=vi.fn();
    modal.close=vi.fn();
    c.open();
    c.select('2028-02-28');
    expect(c.departure()).toBe('2028-03-01');
    await c.review();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Refund ₹1,500.00');
    expect(f.nativeElement.textContent).toContain('no longer reduces');
    await c.confirm();
    expect(changeDates).not.toHaveBeenCalled();
    c.consent.set(true);
    await c.confirm();
    expect(c.preview()).toBeNull();
    expect(c.consent()).toBe(false);
    expect(c.error()).toContain('Review');
    await c.review();
    c.consent.set(true);
    await c.confirm();
    expect(changeDates).toHaveBeenCalledWith('a',{previewId:'p',consent:true});
    expect(modal.close).toHaveBeenCalled();
  });

  it('shows the original booking while a replacement can be abandoned',async()=>{
    const api=setup();
    const abandonMove=vi.fn().mockReturnValue(of(trip));
    Object.assign(api,{abandonMove});
    api.getBooking.mockReturnValueOnce(of({...trip,pendingMove:{moveId:'m',
      expiresAt:new Date(Date.now()+600000).toISOString(),plan:{topUp:'1500.00'}}}));
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Pay difference ₹1,500.00');
    expect(f.nativeElement.querySelectorAll('[role=timer]')).toHaveLength(1);
    await f.componentInstance.abandon();
    expect(abandonMove).toHaveBeenCalledWith('a','m');
    expect(f.componentInstance.trip()?.pendingMove).toBeUndefined();
  });

  it('loads the chosen group, pages, retries errors and shows empty results',async()=>{
    const api=setup();
    const f=TestBed.createComponent(Trips);
    await f.whenStable();
    const c=f.componentInstance;
    expect(api.listBookings).toHaveBeenCalledWith('OTHERS','',0);
    expect(f.nativeElement.textContent).toContain('STY-DEMO');
    await c.load('UPCOMING',1);
    expect(api.listBookings).toHaveBeenCalledWith('UPCOMING','',1);
    api.listBookings.mockReturnValueOnce(throwError(()=>({status:500})));
    await c.load('PAST');
    expect(c.error()).toBeTruthy();
    api.listBookings.mockReturnValueOnce(of({items:[]}));
    await c.load('PAST');
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('No past stays');
  });

  it('shows only the returned booking and maps its state back to the right group',async()=>{
    const api=setup();
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    expect(api.getBooking).toHaveBeenCalledWith('a');
    expect(f.nativeElement.textContent).toContain('Booking confirmed');
    const c=f.componentInstance;
    for(const [state,group] of [['CONFIRMED','UPCOMING'],['CHECKED_IN','ACTIVE'],['CHECKED_OUT','PAST'],
      ['PENDING_PAYMENT','PENDING'],['EXPIRED','OTHERS'],['NO_SHOW','OTHERS']]){
      c.trip.set({...trip,state});
      expect(c.group()).toBe(group);
    }
    api.getBooking.mockReturnValueOnce(throwError(()=>({status:404})));
    await c.load();
    expect(c.trip()).toBeNull();
    expect(c.error()).toBeTruthy();
  });

  it('announces the allocation in source order and requires fresh consent',async()=>{
    const api=setup();
    api.previewCancellation.mockReturnValue(of({previewId:'p',retained:'5600.00',refund:'3400.00',amountDue:'0.00',
      collected:'9100.00',previouslyCommitted:'100.00',portions:[
        {paymentId:'top-up',amount:'2000.00'},{paymentId:'original',amount:'1400.00'}]}));
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    const dialog=f.nativeElement.querySelector('dialog');
    dialog.showModal=vi.fn();
    await f.componentInstance.preview();
    f.detectChanges();
    expect(dialog.textContent).toContain('Refunded or being processed ₹100.00');
    expect(dialog.querySelector('[aria-label="Refund allocation"]').textContent)
      .toMatch(/2,000\.00.*top-up.*1,400\.00.*original/s);
    expect(dialog.querySelector('button.danger').disabled).toBe(true);
    dialog.querySelector('input').click();
    f.detectChanges();
    expect(dialog.querySelector('button.danger').disabled).toBe(false);
    await f.componentInstance.preview();
    f.detectChanges();
    expect(dialog.querySelector('input').checked).toBe(false);
  });

  it('distinguishes no-show refunds from earlier adjustments and confirms desk collection',async()=>{
    const api=setup();
    const missed={...trip,state:'NO_SHOW',canCancel:false,amountDue:'0.00',retainedCharge:'5600.00'};
    api.getBooking.mockReturnValue(of({...missed,method:'ONLINE'}));
    api.paymentHistory.mockReturnValue(of([{paymentId:'pay_one',amount:'11200.00',status:'CAPTURED',
      refunds:[{refundId:'r',amount:'5600.00',status:'REQUESTED',reason:'NO_SHOW'}]}]));
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    expect(f.nativeElement.textContent).toContain('Missed arrival refund');
    expect(f.nativeElement.textContent).toContain('23:59');
    api.getBooking.mockReturnValue(of({...missed,method:'PAY_AT_HOTEL'}));
    await f.componentInstance.load();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('First-night payment received');
  });

  it('renders each payment once with independent failed and processed refunds',async()=>{
    const api=setup();
    api.getBooking.mockReturnValue(of({...trip,state:'CANCELLED',method:'ONLINE',canCancel:false,
      amountDue:'0.00',retainedCharge:'500.00',collected:'5000.00',refundCommitted:'4500.00',refunded:'1000.00'}));
    api.paymentHistory.mockReturnValue(of([{attemptId:'a',paymentId:'pay_one',amount:'5000.00',status:'CAPTURED',
      refunds:[{refundId:'x',amount:'3500.00',status:'FAILED',reason:'CANCELLED'},
        {refundId:'y',amount:'1000.00',status:'PROCESSED',providerId:'rfnd_test'}]}]));
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    const el=f.nativeElement;
    expect(el.querySelectorAll('.payment')).toHaveLength(1);
    expect(el.querySelectorAll('.portion')).toHaveLength(2);
    expect(el.querySelector('[role=alert]').textContent).toContain('Refund failed');
    expect(el.textContent).toContain('rfnd_test');
    expect(el.textContent).toContain('Charge for this stay ₹500.00');
    expect(el.textContent).toContain('Booking cancelled');
  });

  it('explains zero-charge pending cancellation and coupon release',async()=>{
    const api=setup();
    api.getBooking.mockReturnValue(of({...trip,method:'ONLINE',state:'PENDING_PAYMENT',selection:{coupon:'SAVE'}}));
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    f.nativeElement.querySelector('dialog').showModal=vi.fn();
    await f.componentInstance.preview();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('count towards your coupon limit');
    expect(f.nativeElement.textContent).toContain('no charge');
  });

  it('requires matching preview consent and clears it when stale',async()=>{
    const api=setup();
    const f=TestBed.createComponent(TripDetail);
    await f.whenStable();
    f.detectChanges();
    const dialog=f.nativeElement.querySelector('dialog');
    dialog.showModal=vi.fn();
    dialog.close=vi.fn();
    const c=f.componentInstance;
    api.previewCancellation.mockReturnValueOnce(throwError(()=>({status:500})));
    await c.preview();
    expect(c.failure()).toBeTruthy();
    await c.preview();
    await c.confirm();
    expect(api.cancelBooking).not.toHaveBeenCalled();
    c.consent.set(true);
    api.cancelBooking.mockReturnValueOnce(throwError(()=>({error:{detail:'Stale preview'}})));
    await c.confirm();
    expect(c.failure()).toBe('Stale preview');
    expect(c.amounts()).toBeNull();
    expect(c.consent()).toBe(false);
    await c.preview();
    c.consent.set(true);
    await c.confirm();
    expect(api.cancelBooking).toHaveBeenCalledWith('a',{previewId:'p',consent:true});
    expect(dialog.close).toHaveBeenCalled();
    expect(c.trip()?.state).toBe('CANCELLED');
    expect(c.group()).toBe('OTHERS');
  });
});
