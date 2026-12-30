import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { ActivatedRoute, Router } from '@angular/router';
import { Subject, catchError, of, switchMap, timer } from 'rxjs';
import { City } from '../../api';
import { Discovery, dayAfter, defaults } from './discovery';

@Component({
  selector:'stay-search',
  imports:[FormsModule,MatAutocompleteModule],
  styleUrl:'search.css',
  template:`
    <form class="box" (ngSubmit)="submit()">
      <div class="fields">
        <label>Destination
          <input name="destination" placeholder="City or state" [matAutocomplete]="options"
            [ngModel]="text" (ngModelChange)="lookup($event)" autocomplete="off"/>
          <mat-autocomplete #options="matAutocomplete" [displayWith]="label"
            (optionSelected)="select($event.option.value)">
            @for(city of cities(); track city.id) {
              <mat-option [value]="city">{{label(city)}}</mat-option>
            }
            @if (hint()) { <mat-option disabled>{{hint()}}</mat-option> }
          </mat-autocomplete>
        </label>
        <label>Check-in<input name="arrival" type="date" [min]="dates.checkIn" [max]="lastArrival"
          [ngModel]="arrival" (ngModelChange)="changeDate($event)"/></label>
        <label>Check-out<input name="departure" type="date" [min]="next()" [max]="latest()" [(ngModel)]="departure"/></label>
        <button class="primary" type="submit">Search hotels</button>
      </div>
      @if(error()){ <p role="alert">{{error()}}</p> }
    </form>
  `
})
export class SearchBox {
  private router=inject(Router);
  private route=inject(ActivatedRoute);
  private service=inject(Discovery);
  private queries=new Subject<{text:string; restore?:string}>();
  dates=defaults();
  lastArrival=dayAfter(this.dates.last,-1);
  text='';
  cityId='';
  arrival=this.dates.checkIn;
  departure=this.dates.checkOut;
  cities=signal<City[]>([]);
  hint=signal('');
  error=signal('');
  label=(value:City|string)=>typeof value==='string'?value:value?.name+', '+value?.state;

  constructor() {
    this.queries.pipe(switchMap(({text,restore})=>timer(restore?0:220).pipe(
      switchMap(()=>this.service.cities(text)),
      catchError(()=>of(null))
    )),takeUntilDestroyed()).subscribe(cities=>{
      this.cities.set(cities??[]);
      this.hint.set(!cities?'Unable to load cities. Type to retry.':cities.length?'':'No matching destinations');
      const selected=cities?.find(city=>city.id===this.cityId);
      if(selected) this.select(selected);
    });
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe(p=>{
      this.arrival=p.get('checkIn')??this.dates.checkIn;
      this.departure=p.get('checkOut')??this.dates.checkOut;
      this.cityId=p.get('cityId')??'';
      this.text='';
      if(this.cityId) this.queries.next({text:'',restore:this.cityId});
    });
  }

  lookup(value:string|City) {
    if(typeof value!=='string') return;
    this.cityId='';
    this.text=value;
    this.cities.set([]);
    this.hint.set('Looking for cities…');
    this.queries.next({text:value.trim()});
  }

  select(city:City) {
    this.cityId=city.id??'';
    this.text=this.label(city);
    this.error.set('');
  }

  next() { return dayAfter(this.arrival); }
  latest() { return [dayAfter(this.arrival,30),this.dates.last].sort()[0]; }

  changeDate(value:string) {
    this.arrival=value;
    if(this.departure<=value || this.departure>this.latest()) this.departure=this.next();
  }

  submit() {
    if(!this.cityId) return this.error.set('Select a city from the suggestions.');
    if(!this.arrival || this.arrival<this.dates.checkIn || !this.departure ||
      this.departure<this.next() || this.departure>this.latest())
      return this.error.set('Choose 1–30 nights with checkout within 180 days.');
    this.error.set('');
    const queryParams={cityId:this.cityId,checkIn:this.arrival,checkOut:this.departure,room:['2,0'],page:0};
    void this.router.navigate(['/search'],{queryParams,queryParamsHandling:'merge'});
  }
}
