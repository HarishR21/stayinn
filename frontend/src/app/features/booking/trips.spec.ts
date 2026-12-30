import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, BookingsService } from '../../api';
import Trips from './trips';
import TripDetail from './detail';

describe('My Trips',()=>{
  const trip={bookingId:'a',bookingReference:'STY-DEMO',hotelName:'Bay',state:'CONFIRMED',canCancel:true,
    totalPrice:'5000.00',amountDue:'5000.00',quote:{rooms:[]}};
  function setup(){
    const api={getBooking:vi.fn().mockReturnValue(of(trip)),listBookings:vi.fn().mockReturnValue(of({
        items:[trip],page:0,size:10,totalElements:12})),
      previewCancellation:vi.fn().mockReturnValue(of({previewId:'p',retained:'2500.00',refund:'0.00',amountDue:'2500.00'})),
      cancelBooking:vi.fn().mockReturnValue(of({...trip,state:'CANCELLED',canCancel:false,amountDue:'2500.00'}))};
    const snapshot={paramMap:convertToParamMap({id:'a'}),queryParamMap:convertToParamMap({group:'OTHERS'})};
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:ActivatedRoute,useValue:{snapshot}},
      {provide:AuthService,useValue:{csrf:()=>of({})}},{provide:BookingsService,useValue:api}]});
    return api;
  }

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
    expect(f.nativeElement.textContent).toContain('No stays');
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
