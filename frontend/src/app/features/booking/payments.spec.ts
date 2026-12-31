import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, BookingsService } from '../../api';
import TripDetail from './detail';
import { RazorpayCheckout } from './razorpay-checkout';

describe('Online payment',()=>{
  async function setup(){
    const pending={bookingId:'id',method:'ONLINE',state:'PENDING_PAYMENT',expiresAt:new Date(Date.now()+590000).toISOString()};
    const api={getBooking:vi.fn().mockReturnValue(of(pending)),paymentHistory:vi.fn().mockReturnValue(of([])),
      startPayment:vi.fn().mockReturnValue(of({attemptId:'attempt'})),verifyPayment:vi.fn().mockReturnValue(of({state:'CONFIRMED'}))};
    const checkout={open:vi.fn().mockResolvedValue(null)};
    TestBed.configureTestingModule({providers:[provideRouter([]),
      {provide:ActivatedRoute,useValue:{snapshot:{paramMap:convertToParamMap({id:'id'})}}},
      {provide:AuthService,useValue:{csrf:()=>of({})}},{provide:BookingsService,useValue:api},
      {provide:RazorpayCheckout,useValue:checkout}]});
    const fixture=TestBed.createComponent(TripDetail);
    await fixture.whenStable();
    return {fixture,api,checkout,c:fixture.componentInstance};
  }

  it('dismisses, retries and verifies only the returned evidence',async()=>{
    const {c,api,checkout}=await setup();
    expect(c.remaining()).toMatch(/^9:/);
    await c.pay();
    expect(api.verifyPayment).not.toHaveBeenCalled();
    expect(c.paymentMessage()).toContain('closed');
    const evidence={paymentId:'pay_a',orderId:'order_b',signature:'signed'};
    checkout.open.mockResolvedValue(evidence);
    api.getBooking.mockReturnValue(of({state:'CONFIRMED',method:'ONLINE'}));
    await Promise.all([c.pay(),c.pay()]);
    expect(api.verifyPayment).toHaveBeenCalledExactlyOnceWith('attempt',evidence);
    expect(c.group()).toBe('UPCOMING');
  });

  it('refreshes at expiry, hides payment and shows a late refund',async()=>{
    const {fixture,c,api}=await setup();
    api.getBooking.mockReturnValue(of({state:'EXPIRED',method:'ONLINE'}));
    api.paymentHistory.mockReturnValue(of([{attemptId:'one',refundId:'refund',refundStatus:'REQUESTED',refundAmount:'5000.00'}]));
    c.trip.set({...c.trip(),expiresAt:new Date(0).toISOString()});
    c.tick();
    await fixture.whenStable();
    fixture.detectChanges();
    await c.pay();
    expect(api.startPayment).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('Refund ₹5,000.00 · Requested');
    expect(fixture.nativeElement.textContent).toContain('Your payment window has ended');
    expect(fixture.nativeElement.textContent).not.toContain('REQUESTED');
    expect(fixture.nativeElement.querySelector('[role=timer]')).toBeNull();
  });

  it('keeps a recoverable trip after order and history errors',async()=>{
    const {api,c}=await setup();
    api.startPayment.mockReturnValue(throwError(()=>new Error()));
    api.paymentHistory.mockReturnValue(throwError(()=>new Error()));
    await c.pay();
    expect(c.paymentMessage()).toContain('Check status');
    expect(c.historyError()).toBe(true);
    expect(c.busy()).toBe(false);
  });

  it('rejects a non-test key before loading a script',async()=>{
    await expect(new RazorpayCheckout().open({keyId:'live'})).rejects.toThrow('Invalid test order');
  });
});
