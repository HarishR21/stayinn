import { Rupees, StayDate, GuestStatus, PartySize } from '../guest-display';
import { Component, DestroyRef, inject, signal, viewChild, ElementRef } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom, switchMap } from 'rxjs';
import { AuthService, BookingsService, Trip, Preview, PaymentEntry } from '../../api';
import { RazorpayCheckout } from './razorpay-checkout';
import { MoveDates } from './move-dates';
import { Breakdown } from '../stay/breakdown';

@Component({
  imports:[Rupees, StayDate, GuestStatus, PartySize,RouterLink,Breakdown,MoveDates],
  styles:`.outcome{padding:1.4rem;border-radius:1.15rem;background:var(--wash);margin:.65rem 0}
    .confirmed{background:#e6f8f1;color:#084d3b}
    .confirmed .guest-kicker{color:#10624e}
    .confirmed h1::before{content:'✓';margin-right:.6rem}
    .pay-now{border:2px solid var(--action)}
    .pay-now .primary{min-width:min(100%,13rem);min-height:3rem}
    .balance{background:white}
    .balance>strong{color:var(--action)}
    @media(max-width:480px){.pay-now button{width:100%}}`,
  styleUrls:['./trips.css'],
  template:`
    <a routerLink="/my-trips" [queryParams]="{group:group()}">← My Trips</a>
    @if(error()){
      <p role="alert">{{error()}}</p><button (click)="load()">Retry</button>
    } @else if(trip();as t){
      <header class="outcome" [class.confirmed]="t.state==='CONFIRMED'">
        <p class="guest-kicker">Booking reference · <strong>{{t.bookingReference}}</strong></p>
        <h1>{{t.state==='CONFIRMED'?'Booking confirmed':t.state==='CANCELLED'?'Booking cancelled':t.state==='PENDING_PAYMENT'?'Complete your booking':'Booking details'}}</h1>
        @if(t.state==='CONFIRMED'){
          <p>You’re all set. Keep this reference handy for check-in.</p>
        } @else {<span class="badge">{{t.state | guestStatus}}</span>}
      </header>
      <section class="balance">
        <h2>{{t.hotelName}}</h2>
        <p>Check-in <time [attr.datetime]="t.checkIn">{{t.checkIn | stayDate}}</time> at noon · Check-out <time [attr.datetime]="t.checkOut">{{t.checkOut | stayDate}}</time> at 11 am (hotel time)</p>
        @if (t.checkedOutAt) {
          <p>Checked out {{departureTime(t.checkedOutAt,t.zone!)}} · {{t.zone}}</p>
          <p>Checkout refund {{t.checkoutRefund | rupees}}</p>
        }
        <p>Booked total {{t.totalPrice | rupees}} · Includes {{t.quote?.gst | rupees}} GST</p>
        @if(t.selection?.coupon){<p>{{t.datesChanged?"Original coupon":"Coupon"}} · {{t.selection?.coupon}}</p>}
        @if(t.state==='NO_SHOW'){
          <h3>Missed arrival</h3>
          <p>Check-in closed at 23:59 hotel time. The hotel retained the first night for each room and released any later nights.</p>
          @if(t.method==='PAY_AT_HOTEL' && t.amountDue==='0.00' && t.retainedCharge!=='0.00'){
            <p>First-night payment received at the hotel.</p>
          }
        }
        @if(t.retainedCharge!=null){
          <p>Charge for this stay {{t.retainedCharge | rupees}}</p>
          @if(t.method==='PAY_AT_HOTEL'&&t.amountDue!=='0.00'){<p>Outstanding charge payable to the hotel.</p>}
        }
        @if(t.collected){
          <dl class="settlement">
            <dt>Amount paid</dt><dd>{{t.collected | rupees}}</dd>
            <dt>Total refund, including amounts already returned</dt><dd>{{t.refundCommitted | rupees}}</dd>
            <dt>Already refunded</dt><dd>{{t.refunded | rupees}}</dd>
          </dl>
        }
        <strong>Amount due {{t.amountDue | rupees}}</strong>
        @if(t.method==='ZERO_DUE'){<p>No payment required.</p>}
        @else if(t.method==='ONLINE'){<p>Online payment · Razorpay Test Mode</p>}
        @else if(t.amountDue!=='0.00'){<p>Pay at Hotel</p>}
      </section>
      @if(t.state==='CHECKED_OUT'){
        <section aria-labelledby="review-heading">
          <h2 id="review-heading">Review your stay</h2>
          @if(t.canReview){
            <p>Your first name, the month of your stay and your review will be public. Check your review before publishing. You can’t edit it afterwards.</p>
            <fieldset [disabled]="busy()">
              <legend>Rating out of 5</legend>
              @for(score of [1,2,3,4,5];track score){
                <label><input type="radio" name="rating" [value]="score" [checked]="rating()===score"
                  (change)="rating.set(score)"> {{score}}</label>
              }
            </fieldset>
            <label for="feedback">Feedback (optional)</label>
            <textarea id="feedback" rows="4" [disabled]="busy()" [value]="feedback()"
              (input)="feedback.set($any($event.target).value)" aria-describedby="length"></textarea>
            <p id="length" [class.danger]="length()>1000">{{length()}} / 1,000 characters</p>
            @if(reviewError()){<p role="alert">{{reviewError()}}</p>}
            <button class="primary" (click)="publish()" [disabled]="!rating()||busy()||length()>1000">
              {{busy()?'Publishing…':'Publish review'}}
            </button>
          } @else {
            <p role="status">Your review is published.</p>
          }
        </section>
      }
      @if(t.pendingMove;as m){
        <section class="pay-now" aria-labelledby="move-payment">
          <h2 id="move-payment">Complete your date change</h2>
          <p>Your original dates are still confirmed.</p>
          <p>Proposed stay {{m.plan?.replacement?.checkIn | stayDate}} – {{m.plan?.replacement?.checkOut | stayDate}}</p>
          <p>New total {{m.plan?.replacement?.totalPrice | rupees}} · Razorpay Test Mode</p>
          <p>@if(seconds()){Time left to pay <strong role="timer">{{remaining()}}</strong>}
          @else {The payment window has ended. Check your status for the latest update.}</p>
          <button class="primary" [disabled]="busy()||!seconds()" (click)="pay()">Pay difference {{m.plan?.topUp | rupees}}</button>
          <button [disabled]="busy()" (click)="load()">Check status</button>
          <button [disabled]="busy()" (click)="abandon()">Keep original dates</button>
        </section>
      }
      @if(t.canChange){<app-move-dates [trip]="t" (updated)="load()" />}
      @if(t.datesChanged){<p>Your dates have been updated. You can change dates once per booking.</p>}
      @if(t.state==='PENDING_PAYMENT'){
        <section class="pay-now" aria-labelledby="payment-heading">
          <h2 id="payment-heading">Complete payment</h2>
          <p>@if(seconds()){Time left to pay <strong role="timer">{{remaining()}}</strong>}
          @else {The payment window has ended. Check your status for the latest update.}</p>
          <p>If you’ve already paid, check your payment status before trying again. The deadline stays the same.</p>
          <button class="primary" [disabled]="busy()||!seconds()" (click)="pay()">Pay {{t.totalPrice | rupees}}</button>
          <button [disabled]="busy()" (click)="load()">Check status</button>
        </section>
      } @else if(t.state==='EXPIRED'){
        <p role="status">Your payment window has ended. Your booking wasn’t confirmed. Any payment received after the deadline will be refunded in full.</p>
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
              <p><strong>{{entry.amount | rupees}} · {{entry.status | guestStatus}}</strong> · {{entry.paymentId||entry.orderId||entry.attemptId}}</p>
              @if(entry.applied===false){<p>This payment didn’t go towards your booking. You’ll receive a separate refund.</p>}
              @for(part of entry.refunds;track part.refundId){
                @if(part.reason==='NO_SHOW'){<strong>Missed arrival refund</strong>}
                <div class="portion">
                  <p>Refund {{part.amount | rupees}} · {{part.status | guestStatus}} · {{part.refundId}}</p>
                  <small>{{part.reason | guestStatus}} @if(part.providerId){ · Razorpay {{part.providerId}} }</small>
                  @if(part.status==='FAILED'){
                    <p role="alert">Refund failed. Your booking status is unchanged. Keep this refund reference for support.</p>
                  } @else if(part.status!=='PROCESSED'){
                    <p>Awaiting confirmation. Refresh payments to check progress.</p>
                  }
                </div>
              } @empty {
                @if(entry.refundId){<p>Refund {{entry.refundAmount | rupees}} · {{entry.refundStatus | guestStatus}} · {{entry.refundId}}</p>}
              }
              </div>
            } @empty {<p>No payment attempts yet.</p>}
          }
          <button [disabled]="busy()" (click)="load()">Refresh payments</button>
        </section>
      }
      <section>
      <h2>Guest details</h2>
      <p>{{t.selection?.primaryName}} · {{t.email}} · +91 {{t.selection?.mobile}}</p>
      @if(t.selection?.occupants?.length){<p>Additional guests · {{t.selection?.occupants?.join(', ')}}</p>}
      @if(t.selection?.requests){<p>Requests · {{t.selection?.requests}}</p>}
      </section>
      @for(room of t.quote?.rooms;track $index;let i=$index){
        <article>
          <h2>Room {{i+1}} · {{room.name}}</h2>
          @if(t.selection?.stay?.rooms?.[i];as party){<p>{{party.adults | party:party.children}}</p>}
          <strong>{{room.totalPrice | rupees}}</strong>
          <night-breakdown [room]="room"/>
        </article>
      }
      @if(t.canCancel){
        <section>
        <h2>Cancellation policy</h2>
        @if(t.state==='PENDING_PAYMENT'){
          <p>You can cancel this booking at no charge. Any payment received later will be refunded.</p>
        } @else {
          <p>Cancel free more than 24 hours before noon on your arrival date. Later cancellations and missed check-ins cost the first night for each room. You can cancel until you check in or 11:59 pm on arrival day, whichever comes first. All times are local to the hotel.</p>
        }
        <button class="danger" [disabled]="busy()" (click)="preview()">Cancel booking</button>
        <dialog #cancelDialog aria-labelledby="cancel-title" (cancel)="busy()?$event.preventDefault():null">
          <h2 id="cancel-title">Cancel the entire stay?</h2>
          <p>{{t.hotelName}} · {{t.bookingReference}}</p>
          @if(amounts();as value){
            @if(value.collected){
              <p>Paid for this stay {{value.collected | rupees}}</p>
              <p>Refunded or being processed {{value.previouslyCommitted | rupees}}</p>
            }
            <p>Cancellation charge {{value.retained | rupees}}</p>
            <p>Refund {{value.refund | rupees}}</p>
            <p>Amount due {{value.amountDue | rupees}}</p>
            @if(value.portions?.length){
              <h3>Return to original payments</h3>
              <ul aria-label="Refund allocation">
                @for(part of value.portions;track part.paymentId){
                  <li>{{part.amount | rupees}} · {{part.paymentId}}</li>
                }
              </ul>
            }
            @if(t.selection?.coupon){
              <p>{{t.state==='PENDING_PAYMENT'?'This booking won’t count towards your coupon limit.':'Cancelling won’t restore this coupon use.'}}</p>
            }
            <label><input type="checkbox" [checked]="consent()" (change)="consent.set($any($event.target).checked)"> I accept these amounts and want to cancel all rooms.</label>
            <button class="danger" [disabled]="busy()||!consent()" (click)="confirm()">Confirm cancellation</button>
          }
          @if(busy()){<p role="status">Checking booking…</p>}
          @if(t.pendingMove){<p>Cancelling the original stay also releases your proposed dates.</p>}
          @if(failure()){
            <p role="alert">{{failure()}}</p>
            <button [disabled]="busy()" (click)="preview()">Check charges again</button>
          }
          <button [disabled]="busy()" (click)="cancelDialog.close();load()">Close</button>
        </dialog>
        </section>
      }
    } @else {<p role="status" class="guest-loading">Loading booking…</p>}
  `
})
export default class TripDetail {
  departureTime(at:string,zone:string) {
    return new Intl.DateTimeFormat('en-IN',{dateStyle:'medium',timeStyle:'short',timeZone:zone}).format(new Date(at));
  }
  private api=inject(BookingsService);
  private auth=inject(AuthService);
  readonly dialog=viewChild.required<ElementRef<HTMLDialogElement>>('cancelDialog');
  readonly amounts=signal<Preview|null>(null);
  readonly consent=signal(false);
  readonly busy=signal(false);
  readonly rating=signal(0);
  readonly feedback=signal('');
  readonly reviewError=signal('');
  length(){ return Array.from(this.feedback()).length; }

  async publish(){
    if(this.busy()||!this.trip()?.canReview||!this.rating()||this.length()>1000) return;
    this.busy.set(true);
    this.reviewError.set('');
    const input={rating:this.rating(),text:this.feedback()||undefined};
    try {
      await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>this.api.publishReview(this.id,input))));
      this.trip.update(t=>t && {...t,canReview:false});
    } catch(error:any) {
      if(error.status===409) await this.load();
      else this.reviewError.set('Could not publish your review. Please try again.');
    } finally { this.busy.set(false); }
  }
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
    catch(e:any) { this.failure.set(e.error?.detail??'We couldn’t check the cancellation charges. Try again.'); }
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
    } catch { this.paymentMessage.set('We couldn’t cancel the date change. Check your booking before trying again.'); }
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
