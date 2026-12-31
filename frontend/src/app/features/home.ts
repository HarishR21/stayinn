import { Rupees, StayDate } from './guest-display';
import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { toSignal, toObservable } from '@angular/core/rxjs-interop';
import { RouterLink, convertToParamMap } from '@angular/router';
import { catchError, forkJoin, map, of, shareReplay, switchMap } from 'rxjs';
import { AuthService, BookingsService, CatalogService, City } from '../api';
import { GuestAccess } from '../core/guest-access';
import { Discovery, defaults } from './search/discovery';
import { SearchBox } from './search/search-box';
import { BookingGuide } from './booking-guide';

const destinations = [
  { name:'Chennai', state:'Tamil Nadu', photo:'/chennai.jpg', idea:'A morning by the sea' },
  { name:'Coimbatore', state:'Tamil Nadu', photo:'/coimbatore.jpg', idea:'A break near the hills' },
  { name:'Bengaluru', state:'Karnataka', photo:'/bengaluru.jpg', idea:'A weekend in the city' },
];

function matches(city:City, place:typeof destinations[number]) {
  return city.name?.toLowerCase() === place.name.toLowerCase() && city.state === place.state;
}

@Component({
  imports: [Rupees, StayDate, SearchBox, RouterLink, DatePipe, BookingGuide],
  styleUrl: 'home.css',
  templateUrl: 'home.html',
})
export default class Home {
  protected access = inject(GuestAccess);
  private auth=inject(AuthService);
  private bookings=inject(BookingsService);
  protected personal=toSignal(toObservable(this.access.session).pipe(switchMap(session=>{
    if(session?.role!=='GUEST'||session.status!=='ACTIVE') return of(null);
    return forkJoin({
      name:this.auth.myProfile().pipe(map(p=>p.fullName?.trim().split(/\s+/)[0]),catchError(()=>of(undefined))),
      next:this.bookings.listBookings('UPCOMING','',0).pipe(map(p=>p.items?.[0]),catchError(()=>of(undefined)))
    });
  })));
  private discovery = inject(Discovery);
  private catalog = inject(CatalogService).listCities('', undefined, 0, 10).pipe(
    switchMap(page => {
      const first = page.items ?? [];
      if ((page.totalElements ?? 0) <= first.length) return of(first);
      const missing = destinations.filter(place => !first.some(city => matches(city, place)));
      if (!missing.length) return of(first);
      return forkJoin(missing.map(place => this.discovery.cities(place.name).pipe(
        map(cities => cities.filter(city => matches(city, place))),
        catchError(() => of([] as City[])),
      ))).pipe(map(extra => first.concat(extra.flat())));
    }),
    map(cities => cities.filter(city => city.id && city.active !== false)),
    catchError(() => of([] as City[])),
    shareReplay({bufferSize:1, refCount:true}),
  );
  protected cities = toSignal(this.catalog, {initialValue:[] as City[]});
  protected destinations = destinations;
  protected match(place:typeof destinations[number]) {
    return this.cities().find(city => matches(city, place));
  }
  protected shortcuts = toSignal(this.catalog.pipe(map(cities => cities.filter(city =>
    !destinations.some(place => matches(city, place))
  ).slice(0,6))));
  // A single priced example search. Changes to the main form never rewrite these dates or prices.
  protected featured = toSignal(this.catalog.pipe(switchMap(cities => {
    const city = cities[0];
    if (!city) return of(null);
    const {checkIn,checkOut} = defaults();
    const query = {cityId:city.id,checkIn,checkOut,room:['2,0'],sort:'rating,desc'};
    return this.discovery.results(convertToParamMap(query)).pipe(
      map(page => page.items.length ? {city,query,hotels:page.items.slice(0,3)} : null),
      catchError(() => of(null)),
    );
  })));
  protected ideas = [
    { photo:'/bright-hotel.png', title:'A trip with family', copy:'Enter adults and children for each room to compare options that fit your group.' },
    { photo:'/sunlit-boutique.png', title:'A working visit', copy:'Filter for the amenities you need and check the address against your plans.' },
    { photo:'/coastal-resort.png', title:'A weekend away', copy:'Compare the full weekend price and read what recent guests liked about their stay.' },
  ];
}
