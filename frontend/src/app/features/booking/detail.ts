import { Component, DestroyRef, inject, signal, viewChild, ElementRef } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom, switchMap } from 'rxjs';
import { AuthService, BookingsService, Trip, Preview, PaymentEntry } from '../../api';
import { RazorpayCheckout } from './razorpay-checkout';
import { MoveDates } from './move-dates';
import { Breakdown } from '../stay/breakdown';

@Component({
  imports:[RouterLink,Breakdown,MoveDates],
  styleUrls:['./trips.css'],
  template:`
    <a routerLink="/my-trips" [queryParams]="{group:group()}">← My Trips</a>
    @if(error()){
      <p role="alert">{{error()}}</p><button (click)="load()">Retry</button>
    } @else if(trip();as t){
      <h1>{{t.state==='CONFIRMED'?'Booking confirmed':t.state==='CANCELLED'?'Booking cancelled':'Booking details'}}</h1>
      <strong>{{t.bookingReference}}</strong> · <span class="badge">{{t.state?.replaceAll('_',' ')}}</span>
      <section class="balance">
        <h2>{{t.hotelName}}</h2>
        <p>Check-in {{t.checkIn}} at 12:00 · Check-out {{t.checkOut}} at 11:00 (hotel time)</p>
        <p>Booked total ₹{{t.totalPrice}} · Includes ₹{{t.quote?.gst}} GST</p>
        @if(t.selection?.coupon){<p>{{t.datesChanged?"Original coupon":"Coupon"}} · {{t.selection?.coupon}}</p>}
        @if(t.retainedCharge!=null){
          <p>Retained charge ₹{{t.retainedCharge}}</p>
          @if(t.method==='PAY_AT_HOTEL'&&t.amountDue!=='0.00'){<p>Outstanding charge payable to the hotel.</p>}
        }
        @if(t.collected){
          <dl class="settlement">
            <dt>Collected for stay</dt><dd>₹{{t.collected}}</dd>
            <dt>Total refund owed, including completed</dt><dd>₹{{t.refundCommitted}}</dd>
            <dt>Refund completed</dt><dd>₹{{t.refunded}}</dd>
          </dl>
        }
        <strong>Amount due ₹{{t.amountDue}}</strong>
        @if(t.method==='ZERO_DUE'){<p>No payment required.</p>}
        @else if(t.method==='ONLINE'){<p>Online payment · Razorpay Test Mode</p>}
        @else if(t.amountDue!=='0.00'){<p>Pay at Hotel</p>}
      </section>
      @if(t.pendingMove;as m){
        <section aria-labelledby="move-payment">
          <h2 id="move-payment">Complete your date change</h2>
          <p>Your original dates are still confirmed.</p>
          <p>Proposed stay {{m.plan?.replacement?.checkIn}} – {{m.plan?.replacement?.checkOut}}</p>
          <p>New total ₹{{m.plan?.replacement?.totalPrice}} · Razorpay Test Mode</p>
          <p>Time remaining <strong role="timer">{{remaining()}}</strong></p>
          <button class="primary" [disabled]="busy()||!seconds()" (click)="pay()">Pay difference ₹{{m.plan?.topUp}}</button>
          <button [disabled]="busy()" (click)="load()">Check status</button>
          <button [disabled]="busy()" (click)="abandon()">Abandon change</button>
        </section>
      }
      @if(t.canChange){<app-move-dates [trip]="t" (updated)="load()" />}
      @if(t.datesChanged){<p>Dates changed. This stay has used its one date change.</p>}
      @if(t.state==='PENDING_PAYMENT'){
        <section aria-labelledby="payment-heading">
          <h2 id="payment-heading">Complete payment</h2>
          <p>Time remaining <strong role="timer">{{remaining()}}</strong></p>
          <p>Retrying will not extend the hold. If you already paid, check the status before trying again.</p>
          <button class="primary" [disabled]="busy()||!seconds()" (click)="pay()">Pay ₹{{t.totalPrice}}</button>
          <button [disabled]="busy()" (click)="load()">Check status</button>
        </section>
      } @else if(t.state==='EXPIRED'){
        <p role="status">Your hold expired. Any late payment will be refunded in full.</p>
      }
      @if(paymentMessage()){<p role="status">{{paymentMessage()}}</p>}
      @if(t.method==='ONLINE'){
        <section>
          <h2>Payments and refunds</h2>
          @if(historyError()){<p role="alert">Could not load payments.</p>}
          @else if(!history()){<p role="status">Loading payments…</p>}
          @else {
            @for(entry of history();track entry.paymentId||entry.attemptId){
              <div class="payment">
              <p><strong>₹{{entry.amount}} · {{entry.status}}</strong> · {{entry.paymentId||entry.orderId||entry.attemptId}}</p>
              @if(entry.applied===false){<p>This payment was not applied to the stay. It is refunded separately.</p>}
              @for(part of entry.refunds;track part.refundId){
                <div class="portion">
                  <p>Refund ₹{{part.amount}} · {{part.status}} · {{part.refundId}}</p>
                  <small>{{part.reason?.replaceAll('_',' ')}} @if(part.providerId){ · Razorpay {{part.providerId}} }</small>
                  @if(part.status==='FAILED'){
                    <p role="alert">Refund failed. Your booking status is unchanged. Keep this refund reference for support.</p>
                  } @else if(part.status!=='PROCESSED'){
                    <p>Awaiting confirmation. Refresh payments to check progress.</p>
                  }
                </div>
              } @empty {
                @if(entry.refundId){<p>Refund ₹{{entry.refundAmount}} · {{entry.refundStatus}} · {{entry.refundId}}</p>}
              }
              </div>
            } @empty {<p>No payment attempts yet.</p>}
          }
          <button [disabled]="busy()" (click)="load()">Refresh payments</button>
        </section>
      }
      <h2>Guest details</h2>
      <p>{{t.selection?.primaryName}} · {{t.email}} · +91 {{t.selection?.mobile}}</p>
      @if(t.selection?.occupants?.length){<p>Additional guests · {{t.selection?.occupants?.join(', ')}}</p>}
      @if(t.selection?.requests){<p>Requests · {{t.selection?.requests}}</p>}
      @for(room of t.quote?.rooms;track $index;let i=$index){
        <article>
          <h2>Room {{i+1}} · {{room.name}}</h2>
          @if(t.selection?.stay?.rooms?.[i];as party){<p>{{party.adults}} adults · {{party.children}} children</p>}
          <strong>₹{{room.totalPrice}}</strong>
          <night-breakdown [room]="room"/>
        </article>
      }
      @if(t.canCancel){
        <h2>Cancellation policy</h2>
        @if(t.pendingMove;as m){
        <section aria-labelledby="move-payment">
          <h2 id="move-payment">Complete your date change</h2>
          <p>Your original dates are still confirmed.</p>
          <p>Proposed stay {{m.plan?.replacement?.checkIn}} – {{m.plan?.replacement?.checkOut}}</p>
          <p>New total ₹{{m.plan?.replacement?.totalPrice}} · Razorpay Test Mode</p>
          <p>Time remaining <strong role="timer">{{remaining()}}</strong></p>
          <button class="primary" [disabled]="busy()||!seconds()" (click)="pay()">Pay difference ₹{{m.plan?.topUp}}</button>
          <button [disabled]="busy()" (click)="load()">Check status</button>
          <button [disabled]="busy()" (click)="abandon()">Abandon change</button>
        </section>
      }
      @if(t.canChange){<app-move-dates [trip]="t" (updated)="load()" />}
      @if(t.datesChanged){<p>Dates changed. This stay has used its one date change.</p>}
      @if(t.state==='PENDING_PAYMENT'){
          <p>Cancel this unpaid hold at no charge. Any payment received later will be refunded.</p>
        } @else {
          <p>Cancel more than 24 hours before local noon on arrival for no charge. Later cancellations and no-shows cost the first night for every room. Cancellation closes at check-in or 23:59 on arrival, whichever comes first.</p>
        }
        <button class="danger" [disabled]="busy()" (click)="preview()">Cancel booking</button>
        <dialog #cancelDialog aria-labelledby="cancel-title" (cancel)="busy()?$event.preventDefault():null">
          <h2 id="cancel-title">Cancel the entire stay?</h2>
          <p>{{t.hotelName}} · {{t.bookingReference}}</p>
          @if(amounts();as value){
            @if(value.collected){
              <p>Collected for this stay ₹{{value.collected}}</p>
              <p>Already refunded or committed ₹{{value.previouslyCommitted}}</p>
            }
            <p>Retained charge ₹{{value.retained}}</p>
            <p>Refund ₹{{value.refund}}</p>
            <p>Amount due ₹{{value.amountDue}}</p>
            @if(value.portions?.length){
              <h3>Return to original payments</h3>
              <ul aria-label="Refund allocation">
                @for(part of value.portions;track part.paymentId){
                  <li>₹{{part.amount}} · {{part.paymentId}}</li>
                }
              </ul>
            }
            @if(t.selection?.coupon){
              <p>{{t.state==='PENDING_PAYMENT'?'The reserved coupon will be released.':'The coupon use will remain consumed.'}}</p>
            }
            <label><input type="checkbox" [checked]="consent()" (change)="consent.set($any($event.target).checked)"> I accept these amounts and want to cancel all rooms.</label>
            <button class="danger" [disabled]="busy()||!consent()" (click)="confirm()">Confirm cancellation</button>
          }
          @if(busy()){<p role="status">Checking booking…</p>}
          @if(t.pendingMove){<p>Cancelling the original stay also releases your proposed dates.</p>}
          @if(failure()){
            <p role="alert">{{failure()}}</p>
            <button [disabled]="busy()" (click)="preview()">Refresh preview</button>
          }
          <button [disabled]="busy()" (click)="cancelDialog.close();load()">Close</button>
        </dialog>
      }
    } @else {<p role="status">Loading booking…</p>}
  `
})
export default class TripDetail {
  private api=inject(BookingsService);
  private auth=inject(AuthService);
  readonly dialog=viewChild.required<ElementRef<HTMLDialogElement>>('cancelDialog');
  readonly amounts=signal<Preview|null>(null);
  readonly consent=signal(false);
  readonly busy=signal(false);
  readonly failure=signal('');
  async preview(){
    if(this.busy()) return;
    this.amounts.set(null);
    this.consent.set(false);
    this.failure.set('');
    this.busy.set(true);
    const modal=this.dialog().nativeElement;
    if(!modal.open) modal.showModal();
    try { this.amounts.set(await firstValueFrom(this.api.previewCancellation(this.id))); }
    catch(e:any) { this.failure.set(e.error?.detail??'Could not load this preview.'); }
    finally { this.busy.set(false); }
  }

  async confirm(){
    const previewId=this.amounts()?.previewId;
    if(!previewId||!this.consent()||this.busy()) return;
    this.busy.set(true);
    try {
      const trip=await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>
        this.api.cancelBooking(this.id,{previewId,consent:true}))));
      this.dialog().nativeElement.close();
      this.trip.set(trip);
      await this.loadHistory();
    } catch(e:any){
      this.failure.set(e.error?.detail??'Could not confirm cancellation. Check the booking before retrying.');
    } finally {
      this.consent.set(false);
      this.amounts.set(null);
      this.busy.set(false);
    }
  }
  readonly history=signal<PaymentEntry[]|null>(null);
  readonly historyError=signal(false);
  private async loadHistory(){
    if(this.trip()?.method!=='ONLINE') return;
    this.history.set(null);
    this.historyError.set(false);
    try { this.history.set(await firstValueFrom(this.api.paymentHistory(this.id))); }
    catch { this.historyError.set(true); }
  }
  private id=inject(ActivatedRoute).snapshot.paramMap.get('id')!;
  readonly trip=signal<Trip|null>(null);
  readonly error=signal('');
  private checkout=inject(RazorpayCheckout);
  readonly paymentMessage=signal('');
  readonly seconds=signal(0);
  private refreshed=false;
  constructor(){
    void this.load();
    const timer=setInterval(()=>this.tick(),1000);
    inject(DestroyRef).onDestroy(()=>clearInterval(timer));
  }
  tick(){
    const t=this.trip();
    const deadline=t?.pendingMove?.expiresAt??(t?.state==='PENDING_PAYMENT'?t.expiresAt:null);
    if(!deadline){ this.refreshed=false; this.seconds.set(0); return; }
    const left=Math.max(0,Math.ceil((Date.parse(deadline)-Date.now())/1000));
    this.seconds.set(left);
    if(!left&&!this.busy()&&!this.refreshed){
      this.refreshed=true;
      void this.load();
    }
  }
  remaining(){
    return Math.floor(this.seconds()/60)+':'+String(this.seconds()%60).padStart(2,'0');
  }
  async abandon(){
    const move=this.trip()?.pendingMove?.moveId;
    if(!move||this.busy()) return;
    this.busy.set(true);
    try {
      await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>this.api.abandonMove(this.id,move))));
      await this.load();
    } catch { this.paymentMessage.set('Could not abandon the change. Check status before retrying.'); }
    finally { this.busy.set(false); }
  }
  async pay(){
    const move=this.trip()?.pendingMove?.moveId;
    if(this.busy()||!this.seconds()||(!move&&this.trip()?.state!=='PENDING_PAYMENT')) return;
    this.busy.set(true);
    this.paymentMessage.set('Opening secure test checkout…');
    try {
      const order=await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>move?this.api.startPayment(this.id,move):this.api.startPayment(this.id))));
      const evidence=await this.checkout.open(order);
      if(!evidence){
        this.paymentMessage.set('Checkout closed. Check your payment status before retrying.');
      } else {
        this.paymentMessage.set('Verifying payment…');
        const result=await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>this.api.verifyPayment(order.attemptId!,evidence))));
        this.paymentMessage.set(result.pendingMove||result.state==='PENDING_PAYMENT'?'Awaiting verification. Check status shortly.':'');
      }
    } catch {
      this.paymentMessage.set('Could not confirm payment. Check status before retrying.');
    } finally {
      this.busy.set(false);
      await this.load();
    }
  }
  group(){
    switch(this.trip()?.state){
      case 'CONFIRMED':return 'UPCOMING';
      case 'CHECKED_IN':return 'ACTIVE';
      case 'PENDING_PAYMENT':return 'PENDING';
      case 'CHECKED_OUT':return 'PAST';
      default:return 'OTHERS';
    }
  }
  async load(){
    this.trip.set(null);
    this.error.set('');
    try { this.trip.set(await firstValueFrom(this.api.getBooking(this.id)));
      this.tick();
      await this.loadHistory();
      if(!this.trip()?.pendingMove&&this.trip()?.state!=='PENDING_PAYMENT') this.paymentMessage.set(''); }
    catch { this.error.set('Booking unavailable. Check your trips and try again.'); }
  }
}
