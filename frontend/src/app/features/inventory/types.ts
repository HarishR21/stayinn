import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { Amenity, AuthService, CatalogService, InventoryService, ManagedType, TypeEdit } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Options } from '../hotel/fields';
import { PhotoPicker, Photos } from '../hotel/photos';

@Component({
  selector:'room-types',
  imports:[MatButton,FormsModule,Options,PhotoPicker],
  providers:[Photos],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    @if (draft(); as row) {
      <fieldset class="panel" [disabled]="busy()">
        <legend>{{current ? 'Edit room type' : 'Add room type'}}</legend>
        <div class="fields">
          <label>Room type name<input required maxlength="120" [(ngModel)]="row.name"/></label>
          <label>Base nightly price (₹)<input required inputmode="decimal" [(ngModel)]="row.price"/></label>
          <label class="wide">Room description<textarea required maxlength="3000" [(ngModel)]="row.description"></textarea></label>
          <label>Maximum occupancy<input type="number" min="1" [ngModel]="row.occupancy" (ngModelChange)="suggest(row,$event)"/></label>
          <label>Maximum adults<input type="number" min="0" [(ngModel)]="row.adults"/></label>
          <label>Maximum children<input type="number" min="0" [(ngModel)]="row.children"/></label>
          <label><input type="checkbox" [(ngModel)]="row.active"/>Active room type</label>
        </div>
        <p>Inactive types keep their rooms and stop accepting new bookings.</p>
        <amenity-options [options]="options" [selected]="row.amenities"/>
        <hotel-photos [items]="row.images"/>
        <div class="actions">
          <button matButton="filled" [disabled]="!ready" (click)="save(row)">Save room type</button>
          <button class="link" (click)="close()">Cancel</button>
        </div>
      </fieldset>
      @if (busy()) { <p role="status">Working…</p> }
      @if (error()) { <p class="error" role="alert">{{error()}}</p> }
    } @else {
      <div class="actions section-heading"><h2>Room types</h2><button matButton="filled" (click)="open()">Add room type</button></div>
      @for (type of items(); track type.id) {
        <article class="panel">
          <div class="actions">
            @if (type.images?.length) { <img width="96" height="72" class="rounded-xl" [src]="photos.src(type.images![0])" [alt]="type.name"/> }
            <h3>{{type.name}}</h3>
            <span class="badge" [class.active]="type.active && type.count">{{!type.active?'Inactive':type.count?'Active':'No rooms'}}</span>
            <button class="link" (click)="open(type)" [attr.aria-label]="'Edit '+type.name">Edit</button>
          </div>
          <p>{{type.count}} active rooms · ₹{{type.price}} per night</p>
          <p>Up to {{type.occupancy}} guests · {{type.adults}} adults · {{type.children}} children</p>
          <p>{{type.description}}</p>
        </article>
      } @empty { <p>Add your first room type.</p> }
    }`
})
export class Types {
  readonly items=input.required<ManagedType[]>();
  readonly hotel=input.required<string>();
  readonly version=input.required<number>();
  readonly editing=output<boolean>();
  readonly saved=output<string>();
  readonly photos=inject(Photos);
  private api=inject(InventoryService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  private catalog=inject(CatalogService);
  readonly draft=signal<TypeEdit|null>(null);
  readonly error=signal('');
  readonly busy=signal(false);
  ready=false;
  current?:ManagedType;
  options:Amenity[]=[];

  async open(t?:ManagedType) {
    this.current=t;
    this.editing.emit(true);
    this.draft.set({version:this.version(),name:t?.name??'',description:t?.description??'',price:t?.price??'',
      occupancy:t?.occupancy??2,adults:t?.adults??2,children:t?.children??2,active:t?.active??true,
      amenities:[...t?.amenities??[]],images:[...t?.images??[]]});
    this.error.set('');
    this.busy.set(true);
    this.ready=false;
    this.options=[];
    try {
      for (let page=0;;page++) {
        const result=await firstValueFrom(this.catalog.listAmenities('','','ROOM_TYPE',page,50));
        this.options=[...this.options,...result.items??[]];
        if (!result.items?.length || this.options.length>=result.totalElements!) break;
      }
      this.ready=true;
    } catch(e) { this.fail(e); }
    finally { this.busy.set(false); }
  }

  suggest(row:TypeEdit,total:number) {
    if (!this.current && row.adults===row.occupancy) row.adults=total;
    if (!this.current && row.children===row.occupancy) row.children=total;
    row.occupancy=total;
  }

  close() {
    this.draft()?.images.forEach(key=>this.photos.remove(key));
    this.draft.set(null);
    this.editing.emit(false);
  }

  async save(row:TypeEdit) {
    if (this.busy() || !this.ready) return;
    if (!row.name.trim() || !row.description.trim()) return this.error.set('Enter a name and description.');
    if (!/^[0-9]{1,13}([.][0-9]{1,2})?$/.test(row.price) || !/[1-9]/.test(row.price))
      return this.error.set('Enter a positive price with up to two decimal places.');
    if (![row.occupancy,row.adults,row.children].every(Number.isInteger) || row.occupancy<1 ||
        Math.min(row.adults,row.children)<0 || Math.max(row.adults,row.children)>row.occupancy || !row.adults && !row.children)
      return this.error.set('Check all three occupancy limits. At least one guest must fit.');
    if (this.current?.active && !row.active && !confirm('Deactivate this room type and stop new sales?')) return;
    this.busy.set(true);
    this.error.set('');
    try {
      const {images,files}=this.photos.gallery(row.images);
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.current ? this.api.editRoomType(this.current.id!,{...row,images},files)
        : this.api.addRoomType(this.hotel(),{...row,images},files));
      this.saved.emit('Room type saved.');
    } catch(e) { this.fail(e); }
    finally { this.busy.set(false); }
  }

  private fail(e:any) {
    if (e.status===401 || e.status===403) this.access.expire();
    else this.error.set(e.error?.detail??'Unable to update room types. Cancel and try again.');
  }
}
