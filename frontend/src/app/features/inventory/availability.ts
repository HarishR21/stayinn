import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AvailabilityCalendar, InventoryService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Switcher } from '../hotel/switcher';

@Component({
  imports:[RouterLink,Switcher],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    <section class="directory">
      <div class="actions">
        <a class="link" [routerLink]="['/partner/hotels',id]">Back to hotel</a>
        <a class="link" [routerLink]="['/partner/hotels',id,'rooms']">Manage rooms</a>
        <hotel-switcher [current]="id"/>
      </div>
      <h1>Availability</h1>
      @if (busy()) { <p role="status">Loading availability…</p> }
      @if (error()) { <p class="error" role="alert">{{error()}}</p> }
      @if (message()) { <p role="status">{{message()}}</p> }
      @if (calendar(); as data) {
        <p class="lead">{{data.hotelName}} · {{data.zone}} · Next 30 nights</p>
        @if (data.status==='SUSPENDED') { <p>Sales are suspended. You can still manage maintenance.</p> }
        @for (row of data.types; track row.id) { <h2>{{row.name}}</h2> }
        @empty { <p>No room types to display.</p> }
      }
      <button class="link" [disabled]="busy()" (click)="load()">Refresh availability</button>
    </section>`
})
export default class AvailabilityPage {
  private api=inject(InventoryService);
  private access=inject(GuestAccess);
  private sequence=0;
  id='';
  readonly busy=signal(false);
  readonly error=signal('');
  readonly message=signal('');
  readonly calendar=signal<AvailabilityCalendar|null>(null);

  constructor() {
    inject(ActivatedRoute).paramMap.pipe(takeUntilDestroyed()).subscribe(params=>{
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
      if (seq===this.sequence) this.calendar.set(data);
    } catch(e:any) {
      if (seq!==this.sequence) return;
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load availability. Check your hotel selection and try again.');
    } finally { if (seq===this.sequence) this.busy.set(false); }
  }
}
