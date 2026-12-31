import { Component, HostListener, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { firstValueFrom, forkJoin } from 'rxjs';
import { InventoryService, ManagedRoom, ManagedType } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Types } from './types';
import { Rooms } from './rooms';
import { MatButton } from '@angular/material/button';

@Component({
  imports:[RouterLink,Types,Rooms,MatButton],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    <section class="directory">
      <a class="link" [routerLink]="['/partner/hotels',id]">Back to hotel</a>
      <h1>Room management</h1>
      @if (busy()) { <p role="status">Loading rooms…</p> }
      @else if (error()) {
        <p class="error" role="alert">{{error()}}</p>
        <button class="link" (click)="load()">Reload</button>
      } @else {
        <p class="lead">{{hotel}} · {{types.length}} room types · {{rooms.length}} physical rooms</p>
        <a class="link" [routerLink]="['/partner/hotels',id,'availability']">Availability</a>
        @if (message()) { <p role="status">{{message()}}</p> }
        <div class="actions my-4" role="group" aria-label="Inventory views">
          <button [matButton]="physical?'outlined':'filled'" [attr.aria-pressed]="!physical" [disabled]="editing" (click)="physical=false">Room types</button>
          <button [matButton]="physical?'filled':'outlined'" [attr.aria-pressed]="physical" [disabled]="editing" (click)="physical=true">Physical rooms</button>
          <button class="link" [disabled]="editing" (click)="load()">Refresh inventory</button>
        </div>
        @if (physical) {
          <p>Find a room by number, floor or type. Edit its details or take it out of service.</p>
          <physical-rooms [items]="rooms" [types]="types" [hotel]="id" [version]="version"
            (editing)="editing=$event;message.set('')" (saved)="load($event)"/>
        } @else {
          <room-types [items]="types" [hotel]="id" [version]="version"
            (editing)="editing=$event;message.set('')" (saved)="load($event)"/>
        }
      }
    </section>`
})
export default class Management {
  private api=inject(InventoryService);
  private access=inject(GuestAccess);
  private sequence=0;
  id='';
  hotel='';
  version=0;
  types:ManagedType[]=[];
  rooms:ManagedRoom[]=[];
  editing=false;
  physical=false;
  readonly busy=signal(true);
  readonly error=signal('');
  readonly message=signal('');

  constructor() {
    inject(ActivatedRoute).paramMap.pipe(takeUntilDestroyed()).subscribe(params=>{
      this.id=params.get('id')!;
      void this.load();
    });
  }

  canLeave() { return !this.editing || confirm('Discard your room changes?'); }
  @HostListener('window:beforeunload',['$event'])
  unload(event:BeforeUnloadEvent) { if (this.editing) event.preventDefault(); }

  async load(message='') {
    const seq=++this.sequence;
    this.editing=false;
    this.busy.set(true);
    this.message.set(message);
    this.error.set('');
    this.types=[];
    this.rooms=[];
    try {
      const [types,rooms]=await firstValueFrom(forkJoin([
        this.api.listRoomTypes(this.id),this.api.listRooms(this.id)
      ]));
      if (seq!==this.sequence) return;
      if (types.version!==rooms.version) return this.error.set('Inventory changed while loading. Reload to continue.');
      this.hotel=types.hotelName!;
      this.version=types.version!;
      this.types=types.items??[];
      this.rooms=rooms.items??[];
    } catch (e:any) {
      if (seq!==this.sequence) return;
      if (e.status===401 || e.status===403) this.access.expire();
      this.error.set('Unable to load rooms. Check that you own an approved or suspended hotel.');
    } finally { if (seq===this.sequence) this.busy.set(false); }
  }
}
