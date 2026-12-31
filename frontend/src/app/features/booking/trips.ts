import { Rupees, StayDate, GuestStatus } from '../guest-display';
import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { BookingsService, Trip, TripPage } from '../../api';

@Component({
  imports:[Rupees, StayDate, GuestStatus,RouterLink],
  styleUrls:['./trips.css','./trip-cards.css'],
  template:`
    <h1>My Trips</h1>
    <p>View your booking details, payments and past stays.</p>
    <nav aria-label="Trip groups">
      @for(tab of tabs;track tab[0]){
        <button [attr.aria-pressed]="group()===tab[0]" [disabled]="loading()" (click)="load(tab[0])">{{tab[1]}}</button>
      }
    </nav>
    @if(loading()){<p class="guest-loading" role="status">Loading stays…</p>}
    @else if(error()){
      <p role="alert">{{error()}}</p><button (click)="load(group())">Retry</button>
    } @else if(data();as page){
      @for(trip of page.items;track trip.bookingId){
        <article class="trip">
          <div class="cover" aria-hidden="true">
            @if(trip.cover){<img #photo [src]="'/api/v1/images/'+trip.cover" loading="lazy" alt="" (error)="photo.hidden=true" />}
            <span>{{trip.checkIn | stayDate}}</span>
          </div>
          <div class="summary">
          <span class="badge" [class.ready]="trip.state==='CONFIRMED'||trip.state==='CHECKED_IN'" [class.waiting]="trip.state==='PENDING_PAYMENT'">{{trip.state | guestStatus}}</span>
          <h2>{{trip.hotelName}}</h2>
          <p>{{trip.checkIn | stayDate}} → {{trip.checkOut | stayDate}} · {{trip.quote?.rooms?.length}} {{trip.quote?.rooms?.length===1?'room':'rooms'}}</p>
          @if(guests(trip);as count){<p>{{count}} {{count===1?'guest':'guests'}}</p>}
          @if(trip.method==='PAY_AT_HOTEL' && trip.state==='CONFIRMED'){<p>Pay at the hotel</p>}
          @if(trip.pendingMove){<p>Your date change needs payment.</p>}
          <dl class="facts">
            <div><dt>Booking reference</dt><dd>{{trip.bookingReference}}</dd></div>
            <div><dt>Stay total</dt><dd>{{trip.totalPrice | rupees}}</dd></div>
            <div><dt>Amount due</dt><dd>{{trip.amountDue | rupees}}</dd></div>
          </dl>
          <a [routerLink]="['/my-trips',trip.bookingId]">{{action(trip)}}</a>
          </div>
        </article>
      } @empty {
        <div class="empty">
          <h2>{{empty[group()]}}</h2>
          <p>{{tips[group()]}}</p>
          <a routerLink="/">Find a stay →</a>
        </div>
      }
      @if(page.totalElements!>10){
        <button [disabled]="!page.page" (click)="load(group(),page.page!-1)">Previous</button>
        Page {{page.page!+1}}
        <button [disabled]="(page.page!+1)*10>=page.totalElements!" (click)="load(group(),page.page!+1)">Next</button>
      }
    }`
})
export default class Trips {
  readonly tabs=[['UPCOMING','Upcoming'],['PENDING','Awaiting payment'],['ACTIVE','Current stays'],
    ['PAST','Past'],['OTHERS','Cancelled & expired']];
  readonly empty:Record<string,string>={
    UPCOMING:'No upcoming stays',PENDING:'No payments waiting',ACTIVE:'No stays in progress',
    PAST:'No past stays',OTHERS:'No cancelled or expired bookings'
  };
  readonly tips:Record<string,string>={
    UPCOMING:'Planning a break? Compare a city weekend with a night by the coast. Your confirmed stays will appear here.',
    ACTIVE:'Once the hotel checks you in, open this tab to find your current stay.',
    PENDING:'Bookings awaiting online payment appear here until the payment deadline.',
    PAST:'Completed stays appear here after checkout. Open a booking to share a review.',
    OTHERS:'Cancelled stays, missed check-ins and bookings whose payment window has ended appear here.',
  };
  guests(trip:Trip){
    return trip.selection?.stay?.rooms?.reduce((total,room)=>total+room.adults+room.children,0);
  }
  action(trip:Trip){
    if(trip.state==='PENDING_PAYMENT'||trip.pendingMove) return 'Continue to payment';
    if(trip.canReview) return 'Write a review';
    return trip.state==='CONFIRMED'?'Manage booking':'View booking';
  }
  private api=inject(BookingsService);
  readonly data=signal<TripPage|null>(null);
  readonly group=signal('UPCOMING');
  readonly loading=signal(false);
  readonly error=signal('');
  constructor(){
    const group=inject(ActivatedRoute).snapshot.queryParamMap.get('group');
    void this.load(this.tabs.find(t=>t[0]===group)?.[0]??'UPCOMING');
  }
  async load(group:string,page=0) {
    if(this.loading()) return;
    this.group.set(group);
    this.loading.set(true);
    this.error.set('');
    try { this.data.set(await firstValueFrom(this.api.listBookings(group,'',page))); }
    catch { this.error.set('Unable to load your trips. Please try again.'); }
    finally { this.loading.set(false); }
  }
}
