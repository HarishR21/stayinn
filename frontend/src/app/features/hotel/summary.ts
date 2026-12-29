import { Component, inject, input } from '@angular/core';
import { Listing } from '../../api';
import { Photos } from './photos';

@Component({
  selector:'listing-summary',
  styleUrls:['../auth/accounts.css','./hotel.css'],
  template:`
    @let row=value();
    <article class="panel">
      <h2>{{row.name}}</h2>
      <p>{{row.address}}, {{city()}}, India {{row.pin}}</p>
      @if (row.latitude!=null) { <p>{{row.latitude}}, {{row.longitude}}</p> }
      <p>+91 {{row.phone}} · {{row.email}}</p>
      <p>Check-in 12:00 · Check-out 11:00 ({{row.zone}})</p>
      <p class="mt-4 whitespace-pre-wrap">{{row.description}}</p>
      <p class="mt-3 font-semibold">{{labels(row.amenities)}}</p>
      <div class="gallery">
        @for (key of row.images; track key) { <img [src]="photos.src(key)" [alt]="row.name+' photo '+($index+1)" /> }
      </div>
    </article>
    @for (type of row.types; track type) {
      <article class="panel">
        <h2>{{type.name}} · ₹{{type.price}} per night</h2>
        <p class="whitespace-pre-wrap">{{type.description}}</p>
        <p>Up to {{type.occupancy}} guests · {{type.adults}} adults max · {{type.children}} children max</p>
        <p class="font-semibold">{{labels(type.amenities)}}</p>
        <div class="gallery">
          @for (key of type.images; track key) { <img [src]="photos.src(key)" [alt]="type.name+' photo '+($index+1)" /> }
        </div>
        <h3>Rooms ({{type.rooms.length}})</h3>
        <div class="choices">
          @for (room of type.rooms; track room.number) {
            <span class="badge">{{room.number}} @if(room.floor){ · Floor {{room.floor}} }</span>
          }
        </div>
      </article>
    }`
})
export class Summary {
  readonly photos=inject(Photos);
  readonly value=input.required<Listing>();
  readonly names=input.required<Record<string,string>>();
  readonly city=input.required<string>();
  labels(ids:string[]) { return ids.map(id=>this.names()[id]).join(' · '); }
}
