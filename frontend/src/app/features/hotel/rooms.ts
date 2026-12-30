import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Amenity, UnitType } from '../../api';
import { Options } from './fields';
import { PhotoPicker, Photos } from './photos';

export function newType():UnitType {
  return {name:'',description:'',price:'',occupancy:2,adults:2,children:2,rooms:[],images:[],amenities:[]};
}

export function roomError(types:UnitType[]) {
  const names=new Set<string>();
  for (const type of types) {
    const name=type.name.trim().replace(/\s+/g,' ').toLowerCase();
    if (!name || !type.description.trim()) return 'Enter a name and description for every room type.';
    if (names.has(name)) return 'Give each room type a unique name.';
    names.add(name);
    if (!(Number(type.price)>0)) return 'Enter a positive nightly rate.';
    if (!type.occupancy || type.adults>type.occupancy || type.children>type.occupancy || !(type.adults || type.children))
      return 'Allow at least one guest and keep each limit within total occupancy.';
    if (!type.rooms.length) return 'Add at least one room number per type.';
  }
  return types.length ? '' : 'Add a room type.';
}

@Component({
  selector:'room-editor',
  imports:[FormsModule,Options,PhotoPicker],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css'],
  template:`
    <h2>Room types and inventory</h2>
    @for (type of types(); track type; let index=$index) {
      <section class="panel">
        <div class="actions">
          <span>Type {{index+1}} · {{type.rooms.length}} rooms</span>
          @if (types().length>1) { <button class="link" (click)="remove(index)">Remove type</button> }
        </div>
        <div class="fields mt-4">
          <label>Room type name<input required maxlength="120" [(ngModel)]="type.name" /></label>
          <label>Nightly rate (₹)<input required inputmode="decimal" pattern="[0-9]{1,13}([.][0-9]{1,2})?" [(ngModel)]="type.price" /></label>
          <label class="wide">Room description<textarea required maxlength="3000" [(ngModel)]="type.description"></textarea></label>
          <label>Total occupancy<input type="number" min="1" required [ngModel]="type.occupancy"
            (ngModelChange)="type.occupancy=type.adults=type.children=$event" /></label>
          <small class="self-end pb-3">Changing occupancy resets both limits. Adjust them below.</small>
          <label>Maximum adults<input type="number" min="0" required [max]="type.occupancy!" [(ngModel)]="type.adults" /></label>
          <label>Maximum children<input type="number" min="0" required [max]="type.occupancy!" [(ngModel)]="type.children" /></label>
        </div>
        <amenity-options [options]="options()" [selected]="type.amenities"/>
        <hotel-photos [items]="type.images"/>
        <h3>Physical rooms</h3>
        <div class="fields">
          <label>Room numbers<input #batch placeholder="001, G01, A-101, 102..108" /></label>
          <label>Floor (optional)<input #floor maxlength="40" /></label>
        </div>
        <small>Separate numbers with commas. Use two dots for a numeric range, e.g. 001..010.</small>
        <button class="link my-3" (click)="addRooms(type,batch,floor.value)">Add rooms</button>
        @if (invalid()===type) { <p class="error" role="alert">Use unique numbers of up to 40 characters with letters, digits or internal hyphens. Add up to 500 at once.</p> }
        <div class="choices">
          @for (room of type.rooms; track room.number; let i=$index) {
            <button class="badge" [attr.aria-label]="'Remove room '+room.number" (click)="type.rooms.splice(i,1)">
              {{room.number}} {{room.floor}} ×
            </button>
          }
        </div>
      </section>
    }
    <button class="link" (click)="addType()">+ Add room type</button>`
})
export class RoomEditor {
  readonly types=input.required<UnitType[]>();
  readonly options=input.required<Amenity[]>();
  readonly invalid=signal<UnitType|null>(null);
  private photos=inject(Photos);
  addType() { this.types().push(newType()); }
  remove(index:number) { this.types().splice(index,1)[0].images.forEach(key=>this.photos.remove(key)); }

  addRooms(type:UnitType,batch:HTMLInputElement,floor:string) {
    const used=new Set(this.types().flatMap(t=>t.rooms.map(room=>room.number.toUpperCase())));
    const numbers:string[]=[];
    this.invalid.set(type);
    for (const part of batch.value.split(',')) {
      const number=part.trim();
      const range=/^(\d{1,9})\.\.(\d{1,9})$/.exec(number);
      if (range) {
        const start=Number(range[1]),end=Number(range[2]);
        if (end<start || end-start>=500) return;
        for (let i=start;i<=end;i++) numbers.push(String(i).padStart(range[1].length,'0'));
      } else numbers.push(number);
      if (numbers.length>500) return;
    }
    for (const number of numbers) {
      if (number.length>40 || !/^[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*$/.test(number) || used.has(number.toUpperCase())) return;
      used.add(number.toUpperCase());
    }
    type.rooms.push(...numbers.map(number=>({number,floor:floor.trim()})));
    this.invalid.set(null);
    batch.value='';
  }
}
