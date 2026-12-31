import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AvailabilityCalendar, InventoryService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { CalendarGrid, Selection } from './calendar';
import { MaintenancePanel } from './maintenance';
import { NightlyRates } from './rates';

@Component({
  imports:[RouterLink,CalendarGrid,MaintenancePanel,NightlyRates],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    <section class="directory">
      <div class="actions">
        <a class="link" [routerLink]="['/partner/hotels',id]">Back to hotel</a>
        <a class="link" [routerLink]="['/partner/hotels',id,'rooms']">Manage rooms</a>
      </div>
      <h1>{{mode==='rates'?'Rates & pricing':mode==='maintenance'?'Maintenance':'Availability'}}</h1>
      @if(mode==='rates'){<p>Choose a room type and night to review or change nightly pricing.</p>}
      @if(mode==='maintenance'){<p>Choose a night to block rooms for maintenance or release existing blocks.</p>}
      @if (busy()) { <p role="status">Loading availability…</p> }
      @if (error()) { <p class="error" role="alert">{{error()}}</p> }
      @if (message()) { <p role="status">{{message()}}</p> }
      @if (calendar(); as data) {
        <p class="lead">{{data.hotelName}} · {{data.zone}} · Next 30 nights</p>
        @if (data.status==='SUSPENDED') { <p>Sales are suspended. You can still manage maintenance.</p> }
        @if (data.types?.length) {
          <availability-grid [attr.inert]="writing || savingRate?'':null" [rows]="data.types!" [selected]="selected()"
            (choose)="selected.set($event);message.set('')"/>
          @if (selected(); as day) {
            @if(mode!=='maintenance'){
            <nightly-rates [data]="data" [selection]="day" [attr.inert]="writing?'':null"
              (writing)="savingRate=$event" (saved)="load($event)"/>
            }
            @if(mode!=='rates'){
            <room-maintenance [attr.inert]="savingRate?'':null" [data]="data" [selection]="day" [preferred]="preferred"
              (writing)="writing=$event" (saved)="preferred=$event.room;load($event.message)"/>
            }
          }
        } @else { <p>No room types to display.</p> }
      }
      <button class="link" [disabled]="busy() || writing || savingRate" (click)="load()">Refresh availability</button>
    </section>`
})
export default class AvailabilityPage {
  private api=inject(InventoryService);
  private access=inject(GuestAccess);
  readonly mode=inject(ActivatedRoute).snapshot?.data?.['mode'];
  private sequence=0;
  id='';
  preferred='';
  writing=false;
  savingRate=false;
  readonly busy=signal(false);
  readonly error=signal('');
  readonly message=signal('');
  readonly calendar=signal<AvailabilityCalendar|null>(null);
  readonly selected=signal<Selection|null>(null);

  constructor() {
    inject(ActivatedRoute).paramMap.pipe(takeUntilDestroyed()).subscribe(params=>{
      this.selected.set(null);
      this.writing=this.savingRate=false;
      this.preferred='';
      this.id=params.get('id')!;
      void this.load();
    });
  }

  async load(message='') {
    const seq=++this.sequence;
    this.busy.set(true);
    this.calendar.set(null);
    this.message.set(message);
    this.error.set('');
    try {
      const data=await firstValueFrom(this.api.availabilityCalendar(this.id));
      if (seq!==this.sequence) return;
      const previous=this.selected();
      const type=data.types?.find(t=>t.id===previous?.type.id)??data.types?.[0];
      const night=type?.nights?.find(n=>n.date===previous?.night.date)??type?.nights?.[0];
      this.selected.set(type && night ? {type,night} : null);
      this.calendar.set(data);
    } catch(e:any) {
      if (seq!==this.sequence) return;
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load availability. Check your hotel selection and try again.');
    } finally { if (seq===this.sequence) this.busy.set(false); }
  }
}
