import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { ActivatedRoute, Router } from '@angular/router';
import { Subject, catchError, of, switchMap, timer } from 'rxjs';
import { City } from '../../api';
import { Discovery, Party, dayAfter, defaults } from './discovery';

@Component({
  selector:'stay-search',
  imports:[FormsModule,MatAutocompleteModule],
  styleUrls:['search.css','bar.css'],
  template:`
    <form class="box" (ngSubmit)="party.open=false; submit()">
      <div class="fields">
        <label>Destination
          <input #destination name="destination" placeholder="City or state" [matAutocomplete]="options"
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
      <details #party (keydown.escape)="party.open=false; toggle.focus()"
        (focusout)="leave(party,$event)">
        <summary #toggle><span>Rooms &amp; guests</span>{{rooms.length}} {{rooms.length===1?'room':'rooms'}} · {{guests()}} {{guests()===1?'guest':'guests'}}</summary>
        <div class="popover">
        @for(room of rooms; track $index; let i=$index) {
          <fieldset class="party">
            <legend>Room {{i+1}}</legend>
            <label>Adults<input type="number" min="0" step="1" name="adults{{i}}" [(ngModel)]="room.adults"/></label>
            <label>Children<input type="number" min="0" step="1" name="children{{i}}" [(ngModel)]="room.children"/></label>
            @if (rooms.length>1) {
              <button type="button" (click)="rooms.splice(i,1)">Remove room {{i+1}}</button>
            }
          </fieldset>
        }
        @if(rooms.length<4) {
          <button type="button" (click)="rooms.push({adults:1,children:0})">Add room</button>
        }
        <button class="primary" type="button" (click)="party.open=false; toggle.focus()">Done</button>
        </div>
      </details>
      <button class="primary" type="submit">
        <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true" stroke="currentColor" stroke-width="2" fill="none"><circle cx="10" cy="10" r="7"/><path d="m15 15 6 6"/></svg>
        Search hotels
      </button>
      </div>
      @if(error()){ <p role="alert">{{error()}}</p> }
    </form>
  `
})
export class SearchBox {
  private destination = viewChild.required<ElementRef<HTMLInputElement>>('destination');
  focusDestination() {
    const input = this.destination().nativeElement;
    input.focus();
    input.select();
  }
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
  rooms:Party[]=[];
  guests() { return this.rooms.reduce((n,r)=>n+(r.adults||0)+(r.children||0),0); }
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
      this.rooms=p.getAll('room').slice(0,4).map(pair=>{
        const [adults,children]=pair.split(',').map(Number);
        return {adults,children};
      });
      if(!this.rooms.length) this.rooms.push({adults:2,children:0});
      this.text='';
      if(this.cityId) this.queries.next({text:'',restore:this.cityId});
    });
  }

  leave(panel:HTMLDetailsElement,event:FocusEvent) {
    if(event.relatedTarget instanceof Node && !panel.closest("form")?.contains(event.relatedTarget)) panel.open=false;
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
    if(this.rooms.some(r=>[r.adults,r.children].some(v=>!Number.isInteger(v)||v<0) || !r.adults&&!r.children)
      || !this.rooms.some(r=>r.adults>0))
      return this.error.set('Enter whole guest counts, at least one guest per room and one adult overall.');
    this.error.set('');
    const queryParams={cityId:this.cityId,checkIn:this.arrival,checkOut:this.departure,
      room:this.rooms.map(r=>r.adults+','+r.children),page:0};
    const url=this.router.createUrlTree(['/search'],{queryParams,queryParamsHandling:'merge'});
    if(this.router.serializeUrl(url)===this.router.url) this.service.refresh.next();
    else void this.router.navigateByUrl(url);
  }
}
