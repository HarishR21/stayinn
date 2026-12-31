import { Rupees } from '../guest-display';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EMPTY, catchError, startWith, switchMap } from 'rxjs';
import { Amenity, HotelCard } from '../../api';
import { Discovery, Filters, filters } from './discovery';
import { FilterPanel } from './filters';
import { SearchBox } from './search-box';

@Component({
  imports:[Rupees,SearchBox,FilterPanel,RouterLink],
  styleUrls:['search.css','results.css'],
  template:`
    <stay-search #search/>
    @if(catalogError()) { <p role="alert">Amenities unavailable. <button (click)="loadAmenities()">Try again</button></p> }
    <dialog #drawer (close)="opened.set(false)" aria-label="Search filters">
      <button (click)="drawer.close()">Close</button>
      @if(opened()){
        <stay-filters [mobile]="true" [amenities]="amenities()" (update)="apply($event); drawer.close()"/>
      }
    </dialog>
    <div class="layout">
      <aside class="box"><stay-filters [amenities]="amenities()" (update)="apply($event)"/></aside>
      <section>
        <div class="toolbar">
          <h1 aria-live="polite">{{loading()?'Checking availability…':error()?'Search unavailable':
            count()+' '+(count()===1?'stay':'stays')+' found'}}</h1>
          <button class="mobile" (click)="opened.set(true); drawer.showModal()">Filters ({{applied()}})</button>
          <label>Sort by
            <select #order [value]="sort()" (change)="change({sort:order.value,page:0})">
              <option value="totalPrice,asc">Lowest price</option>
              <option value="totalPrice,desc">Highest price</option>
              <option value="rating,desc">Highest rating</option>
              <option value="rating,asc">Lowest rating</option>
            </select>
          </label>
        </div>
        @if(loading()){
          <div class="guest-loading" aria-hidden="true"></div>
          <div class="placeholder" aria-hidden="true"></div>
        } @else if(error()) {
          <p role="alert">{{error()}}</p>
          <button (click)="service.refresh.next()">Search again</button>
        } @else if(!loading() && !items().length) {
          <div class="box empty">
            <h2>No matching stays</h2>
            <p>Try another date or destination. For a group, check how many guests are in each room.</p>
            @if(applied()){
              <button (click)="apply({minPrice:'',maxPrice:'',minRating:'',amenityIds:[]})">Remove all filters</button>
            } @else {
              <button (click)="search.focusDestination()">Change destination</button>
            }
          </div>
        }
        @for(hotel of items(); track hotel.hotelId) {
          <article>
            <div class="cover">
              @if(hotel.cover){
                <img [src]="'/api/v1/images/'+hotel.cover" [alt]="hotel.name" loading="lazy" (error)="missing.hidden=false; photo.hidden=true" #photo/>
              }
              <span #missing [hidden]="!!hotel.cover">Photo unavailable</span>
            </div>
            <div class="info">
              <span class="rating"><span aria-hidden="true">{{hotel.reviewCount?"★ ":""}}</span>{{hotel.reviewCount?hotel.rating+' / 5 · '+hotel.reviewCount+(hotel.reviewCount===1?' review':' reviews'):'New'}}</span>
              <h2>{{hotel.name}}</h2>
              <p>{{hotel.address}}, {{hotel.city}}</p>
              @if(hotel.amenities?.length){
                <ul class="features" aria-label="Hotel amenities">
                  @for(name of hotel.amenities;track $index){<li><span aria-hidden="true">✓</span> {{name}}</li>}
                </ul>
              }
              <h3>Recommended rooms</h3>
              @for(room of hotel.recommendation; track $index) {
                <p>Room {{$index+1}} · {{room.name}}</p>
                @if(room.amenities?.length){<small>{{room.amenities?.join(' · ')}}</small>}
              }
            </div>
            <div class="price">
              <p>{{hotel.roomCount}} {{hotel.roomCount===1?'room':'rooms'}} · {{hotel.nights}} {{hotel.nights===1?'night':'nights'}}</p>
              <small>Total for your stay</small>
              <strong>{{hotel.totalPrice | rupees}}</strong>
              <small>Includes {{hotel.gst | rupees}} GST</small>
              <a class="primary rounded-xl p-3 text-center" [attr.aria-label]="'View details for '+hotel.name" [routerLink]="['/hotels',hotel.hotelId]"
                queryParamsHandling="preserve">View details</a>
            </div>
          </article>
        }
        @if(!loading() && !error() && (count()>10 || page()>0)){
          <nav class="toolbar" aria-label="Result pages">
            <button [disabled]="page()===0" (click)="change({page:page()-1})">Previous</button>
            Page {{page()+1}}
            <button [disabled]="(page()+1)*10>=count()" (click)="change({page:page()+1})">Next</button>
          </nav>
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
  catalogError=signal(false);
  amenities=signal<Amenity[]>([]);
  opened=signal(false);
  sort=signal('');
  applied=signal(0);
  page=signal(0);

  loadAmenities(){
    this.catalogError.set(false);
    this.service.amenities().subscribe({next:data=>this.amenities.set(data),error:()=>this.catalogError.set(true)});
  }

  apply(f:Filters) {
    this.change({minPrice:f.minPrice||null,maxPrice:f.maxPrice||null,minRating:f.minRating||null,
      amenityIds:f.amenityIds.length?f.amenityIds:null,page:0});
  }

  change(queryParams:Record<string,unknown>) {
    void this.router.navigate([],{relativeTo:this.route,queryParams,queryParamsHandling:'merge'});
  }

  constructor() {
    this.loadAmenities();
    this.route.queryParamMap.pipe(
      switchMap(params=>this.service.refresh.pipe(startWith(undefined),switchMap(()=>{
        this.loading.set(true);
        this.sort.set(params.get('sort')??'totalPrice,asc');
        const f=filters(params);
        this.applied.set([f.minPrice,f.maxPrice,f.minRating,...f.amenityIds].filter(Boolean).length);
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
      this.page.set(data.page);
      this.count.set(data.count);
    });
  }
}
