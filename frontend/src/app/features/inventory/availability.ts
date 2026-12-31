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
  styles: `.inventory-tabs{display:flex;gap:.3rem;flex-wrap:wrap;padding:.3rem;background:#e5edf8;border-radius:.85rem;width:fit-content;margin:1.2rem 0}
    .inventory-tabs a{font-weight:650;font-size:.9rem;padding:.7rem .85rem;border-radius:.65rem}
    .inventory-tabs [aria-current]{background:white;color:var(--action);box-shadow:0 2px 5px #112b5014}
    .block-row{display:flex;gap:1rem;align-items:center;flex-wrap:wrap;padding:.75rem 0;border-top:1px solid var(--line);overflow-wrap:anywhere}
    .block-row button{margin-left:auto}`,
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    <section class="directory">
      <div class="actions">
        <a class="link" [routerLink]="['/partner/hotels',id]">Back to hotel</a>
        <a class="link" [routerLink]="['/partner/hotels',id,'rooms']">Manage rooms</a>
      </div>
      <h1>Availability & rates</h1>
      <nav class="inventory-tabs" aria-label="Inventory">
        @for(tab of tabs;track tab[0]){
          <a [routerLink]="['/partner/hotels',id,tab[0]]" [queryParams]="{type:selected()?.type?.id,night:selected()?.night?.date}"
            [attr.aria-current]="mode===tab[0]?'page':null">{{tab[1]}}</a>
        }
      </nav>
      @if(mode==='rates'){<p>Choose a room type and night to review or change nightly pricing.</p>}
      @if(mode==='maintenance'){<p>Choose a room to schedule maintenance or manage its existing blocks.</p>}
      @if (busy()) { <p role="status">Loading availability…</p> }
      @if (error()) { <p class="error" role="alert">{{error()}}</p> }
      @if (message()) { <p role="status">{{message()}}</p> }
      @if (calendar(); as data) {
        <p class="lead">{{data.hotelName}} · {{data.zone}} {{mode==='maintenance'?'':'· Next 30 nights'}}</p>
        @if (data.status==='SUSPENDED') { <p>Sales are suspended. You can still manage maintenance.</p> }
        @if (data.types?.length) {
          @if(mode==='maintenance'){
            <section class="panel">
              <h2>Active & upcoming blocks</h2>
              @for(block of data.blocks;track $index){
                <div class="block-row">
                  <strong>Room {{block.number}}</strong>
                  <span>{{block.starts! > data.today! ? 'Upcoming' : 'Active'}} · {{block.starts}} to {{block.ends}}</span>
                  <span>{{block.reason}}</span>
                  <button class="link" (click)="inspect(data,block.roomId!,block.typeId!,block.starts!)" [disabled]="writing">Manage</button>
                </div>
              } @empty {<p>No rooms are blocked for maintenance.</p>}
            </section>
            <h2>Schedule or release a block</h2>
            <label>Room type<select #typePicker [disabled]="writing" (change)="pick(data,typePicker.value)">
              @for(type of data.types;track type.id){<option [value]="type.id" [selected]="selected()?.type?.id===type.id">{{type.name}}</option>}
            </select></label>
          } @else {
          <availability-grid [pricing]="mode==='rates'" [attr.inert]="writing || savingRate?'':null" [rows]="data.types!" [selected]="selected()"
            (choose)="selected.set($event);message.set('')"/>
          }
          @if (selected(); as day) {
            @if(mode==='rates'){
            <nightly-rates [data]="data" [selection]="day" [attr.inert]="writing?'':null"
              (writing)="savingRate=$event" (saved)="load($event)"/>
            }
            @if(mode==='maintenance'){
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
  readonly tabs=[['availability','Availability'],['rates','Pricing'],['maintenance','Maintenance']];
  private route=inject(ActivatedRoute);
  readonly mode=this.route.snapshot?.data?.['mode']??'availability';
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
    this.route.paramMap.pipe(takeUntilDestroyed()).subscribe(params=>{
      this.selected.set(null);
      this.writing=this.savingRate=false;
      this.preferred='';
      this.id=params.get('id')!;
      void this.load();
    });
  }

  pick(data:AvailabilityCalendar,id:string,date?:string){
    const type=data.types?.find(t=>t.id===id);
    const night=type?.nights?.find(n=>n.date===date)??type?.nights?.[0];
    if(type && night) this.selected.set({type,night});
  }

  inspect(data:AvailabilityCalendar,room:string,type:string,date:string){
    this.preferred=room;
    this.pick(data,type,date);
    setTimeout(()=>document.querySelector('room-maintenance select')?.scrollIntoView({block:'center'}));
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
      const params=this.route.snapshot?.queryParamMap;
      const typeId=previous?.type.id ?? params?.get('type');
      const date=previous?.night.date ?? params?.get('night');
      const type=data.types?.find(t=>t.id===typeId)??data.types?.[0];
      const night=type?.nights?.find(n=>n.date===date)??type?.nights?.[0];
      this.selected.set(type && night ? {type,night} : null);
      this.calendar.set(data);
    } catch(e:any) {
      if (seq!==this.sequence) return;
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load availability. Check your hotel selection and try again.');
    } finally { if (seq===this.sequence) this.busy.set(false); }
  }
}
