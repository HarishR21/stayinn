import { Component, input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Amenity, City, Listing } from '../../api';

@Component({
  selector:'amenity-options',
  styleUrls:['../auth/auth.css','./hotel.css'],
  template:`
    <fieldset>
      <legend>Amenities</legend>
      <div class="choices">
        @for (option of options(); track option.id) {
          <label><input type="checkbox" [checked]="selected().includes(option.id!)"
            (change)="toggle(option.id!)" />{{option.name}}</label>
        } @empty { <small>No amenities available.</small> }
      </div>
    </fieldset>`
})
export class Options {
  readonly options=input.required<Amenity[]>();
  readonly selected=input.required<string[]>();
  toggle(id:string) {
    const index=this.selected().indexOf(id);
    if (index<0) this.selected().push(id);
    else this.selected().splice(index,1);
  }
}

@Component({
  selector:'property-fields',
  imports:[FormsModule],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css'],
  template:`
    @let row=value();
    <h2>Property details</h2>
    <p class="lead">Enter the hotel’s address and front desk contact details.</p>
    <div class="fields">
      <label class="wide">Hotel name<input [(ngModel)]="row.name" required maxlength="150" /></label>
      <label class="wide">Hotel description<textarea [(ngModel)]="row.description" required maxlength="3000" rows="3"></textarea></label>
      <label>City and state<select [(ngModel)]="row.cityId" required>
        <option value="">Choose a destination</option>
        @for (city of cities(); track city.id) { <option [value]="city.id">{{city.name}}, {{city.state}}</option> }
      </select></label>
      <label>PIN code<input [(ngModel)]="row.pin" required inputmode="numeric" pattern="[1-9][0-9]{5}" maxlength="6" /></label>
      <label class="wide">Street address, India<textarea [(ngModel)]="row.address" required maxlength="500"></textarea></label>
      <label>Contact mobile (+91)<input [(ngModel)]="row.phone" required inputmode="numeric" pattern="[0-9]{10}" maxlength="10" /></label>
      <label>Contact email<input type="email" [(ngModel)]="row.email" maxlength="254" required /></label>
      <label>Time zone<select [(ngModel)]="row.zone">
        @for (zone of zones; track zone) { <option [value]="zone">{{zone}}</option> }
      </select></label>
      <p class="self-end pb-3">Check-in 12:00 · Check-out 11:00 local time</p>
      <label>Latitude (optional)<input type="number" step="any" min="-90" max="90" [(ngModel)]="row.latitude" /></label>
      <label>Longitude (optional)<input type="number" step="any" min="-180" max="180" [(ngModel)]="row.longitude" /></label>
    </div>
    @if (!cities().length) { <p class="error mt-4">Ask an Admin to add an active city before submitting a hotel.</p> }`
})
export class PropertyFields {
  readonly cities=input.required<City[]>();
  readonly value=input.required<Listing>();
  readonly zones=Array.from(new Set(['Asia/Kolkata','UTC',...Intl.supportedValuesOf('timeZone')]));
}
