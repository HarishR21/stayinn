import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { BookingsService, TripPage } from '../../api';

@Component({
  imports:[RouterLink],
  styleUrls:['./trips.css'],
  template:`
    <h1>My Trips</h1>
    <p>View your booking details, payments and past stays.</p>
    <nav aria-label="Trip groups">
      @for(tab of tabs;track tab[0]){
        <button [attr.aria-pressed]="group()===tab[0]" [disabled]="loading()" (click)="load(tab[0])">{{tab[1]}}</button>
      }
    </nav>
    @if(loading()){<p role="status">Loading stays…</p>}
    @else if(error()){
      <p role="alert">{{error()}}</p><button (click)="load(group())">Retry</button>
    } @else if(data();as page){
      @for(trip of page.items;track trip.bookingId){
        <article class="trip">
          <span class="badge">{{trip.state?.replaceAll('_',' ')}}</span>
          <h2>{{trip.hotelName}}</h2>
          <p>{{trip.checkIn}} → {{trip.checkOut}} · {{trip.quote?.rooms?.length}} {{trip.quote?.rooms?.length===1?'room':'rooms'}}</p>
          <dl class="facts">
            <div><dt>Booking reference</dt><dd>{{trip.bookingReference}}</dd></div>
            <div><dt>Stay total</dt><dd>₹{{trip.totalPrice}}</dd></div>
            <div><dt>Amount due</dt><dd>₹{{trip.amountDue}}</dd></div>
          </dl>
          <a [routerLink]="['/my-trips',trip.bookingId]">View booking</a>
        </article>
      } @empty {
        <div class="empty">
          <h2>No stays in this group.</h2>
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
  readonly tabs=[['PENDING','Pending Payment'],['UPCOMING','Upcoming'],['ACTIVE','Active Stay'],
    ['PAST','Past'],['OTHERS','Cancelled & Others']];
  readonly tips:Record<string,string>={
    UPCOMING:'Planning a break? Compare a city weekend with a night by the coast. Your confirmed stays will appear here.',
    ACTIVE:'Once the hotel checks you in, open this tab to find your current stay.',
    PENDING:'Bookings awaiting online payment appear here until the payment deadline.',
    PAST:'Completed stays appear here after checkout. Open a booking to share a review.',
    OTHERS:'Check this tab for cancelled stays, expired holds and missed arrivals.',
  };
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
