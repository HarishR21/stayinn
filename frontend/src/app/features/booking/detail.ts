import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { BookingsService, Trip } from '../../api';
import { Breakdown } from '../stay/breakdown';

@Component({
  imports:[RouterLink,Breakdown],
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
        @if(t.selection?.coupon){<p>Coupon · {{t.selection?.coupon}}</p>}
        <strong>Amount due ₹{{t.amountDue}}</strong>
        @if(t.method==='ZERO_DUE'){<p>No payment required.</p>}
        @else if(t.amountDue!=='0.00'){<p>Pay at Hotel</p>}
      </section>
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
        <p>Cancel more than 24 hours before check-in for no charge. Later cancellations and no-shows cost the first night for every room. Cancellation closes at check-in or 23:59 on arrival, whichever comes first.</p>
      }
    } @else {<p role="status">Loading booking…</p>}
  `
})
export default class TripDetail {
  private api=inject(BookingsService);
  private id=inject(ActivatedRoute).snapshot.paramMap.get('id')!;
  readonly trip=signal<Trip|null>(null);
  readonly error=signal('');
  constructor(){ void this.load(); }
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
    try { this.trip.set(await firstValueFrom(this.api.getBooking(this.id))); }
    catch { this.error.set('Booking unavailable. Check your trips and try again.'); }
  }
}
