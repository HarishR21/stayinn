import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { EMPTY, catchError, startWith, switchMap } from 'rxjs';
import { HotelCard } from '../../api';
import { Discovery } from './discovery';
import { SearchBox } from './search-box';

@Component({
  imports:[SearchBox],
  styleUrls:['search.css','results.css'],
  template:`
    <stay-search/>
    <div class="layout">
      <section>
        <div class="toolbar">
          <h1 aria-live="polite">{{loading()?'Checking availability…':error()?'Search unavailable':
            count()+' '+(count()===1?'stay':'stays')+' found'}}</h1>
        </div>
        @if(error()) {
          <p role="alert">{{error()}}</p>
          <button (click)="service.refresh.next()">Retry search</button>
        } @else if(!loading() && !items().length) {
          <div class="box">No matching stays. Try changing the dates or number of rooms.</div>
        }
        @for(hotel of items(); track hotel.hotelId) {
          <article>
            <img [src]="'/api/v1/images/'+hotel.cover" [alt]="hotel.name" loading="lazy"/>
            <div class="info">
              <span class="rating">{{hotel.reviewCount?hotel.rating+' / 5 · '+hotel.reviewCount+' reviews':'New'}}</span>
              <h2>{{hotel.name}}</h2>
              <p>{{hotel.address}}, {{hotel.city}}</p>
              <p class="features">{{hotel.amenities?.join(' · ')}}</p>
              <h3>Recommended rooms</h3>
              @for(room of hotel.recommendation; track $index) {
                <p>Room {{$index+1}} · {{room.name}}</p>
                @if(room.amenities?.length){<small>{{room.amenities?.join(' · ')}}</small>}
              }
            </div>
            <div class="price">
              <p>{{hotel.roomCount}} {{hotel.roomCount===1?'room':'rooms'}} · {{hotel.nights}} {{hotel.nights===1?'night':'nights'}}</p>
              <strong>₹{{hotel.totalPrice}}</strong>
              <small>Includes ₹{{hotel.gst}} GST</small>
            </div>
          </article>
        }
      </section>
    </div>
  `
})
export default class Results {
  service=inject(Discovery);
  route=inject(ActivatedRoute);
  router=inject(Router);
  items=signal<HotelCard[]>([]);
  count=signal(0);
  loading=signal(false);
  error=signal('');

  constructor() {
    this.route.queryParamMap.pipe(
      switchMap(params=>this.service.refresh.pipe(startWith(undefined),switchMap(()=>{
        this.loading.set(true);
        this.error.set('');
        this.items.set([]);
        return this.service.results(params).pipe(catchError(err=>{
          this.error.set(err.status===400?'Check your destination, dates, rooms and filters.':'Unable to load stays. Please retry.');
          this.loading.set(false);
          return EMPTY;
        }));
      }))),takeUntilDestroyed()
    ).subscribe(data=>{
      this.loading.set(false);
      this.items.set(data.items);
      this.count.set(data.count);
    });
  }
}
