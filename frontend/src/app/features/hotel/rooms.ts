import { Component, inject, input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Amenity, UnitType } from '../../api';
import { RoomDrafts, capacityError } from './room-draft';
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
    const problem=capacityError(type);
    if (problem) return problem;
    if (!type.rooms.length) return 'Add at least one room number per type.';
  }
  return types.length ? '' : 'Add a room type.';
}

@Component({
  selector:'room-editor',
  imports:[FormsModule,Options,PhotoPicker],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css','./rooms.css'],
  templateUrl:'rooms.html'
})
export class RoomEditor {
  readonly types=input.required<UnitType[]>();
  readonly options=input.required<Amenity[]>();
  readonly drafts=input(new RoomDrafts());
  readonly limits=["occupancy","adults","children"] as const;
  readonly capacityError=capacityError;
  private photos=inject(Photos);

  total() { return this.types().reduce((sum,type)=>sum+type.rooms.length,0); }
  onEnter(event:Event,type:UnitType) {
    if (event.target instanceof HTMLInputElement) {
      event.preventDefault();
      this.drafts().get(type).add(this.types());
    }
  }
  addType() { this.types().push(newType()); }
  remove(index:number) { this.types().splice(index,1)[0].images.forEach(key=>this.photos.remove(key)); }
}
