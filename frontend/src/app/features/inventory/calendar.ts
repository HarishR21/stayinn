import { Component, input, output } from '@angular/core';
import { DatePipe } from '@angular/common';
import { CalendarNight, CalendarRow } from '../../api';

export interface Selection { type:CalendarRow; night:CalendarNight }

@Component({
  selector:'availability-grid',
  imports:[DatePipe],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css','./calendar.css'],
  template:`
    <p id="calendar-help">Select a night to see its details below. Scroll across for more dates.</p>
    <div class="scroll" role="region" tabindex="0" aria-label="Nightly availability" aria-describedby="calendar-help">
      <table>
        <thead><tr>
          <th scope="col">Room type</th>
          @for (night of rows()[0]?.nights; track night.date) {
            <th scope="col">{{night.date | date:'EEE, d MMM'}}</th>
          }
        </tr></thead>
        <tbody>
          @for (type of rows(); track type.id) {
            <tr>
              <th scope="row">{{type.name}} @if (!type.active) { <small>Inactive</small> }</th>
              @for (night of type.nights; track night.date) {
                <td>
                  <button [class.full]="night.soldOut" [class.closed]="!type.active"
                    [attr.aria-pressed]="selected()?.type?.id===type.id && selected()?.night?.date===night.date"
                    [attr.aria-label]="type.name+' '+night.date+', '+night.free+' free, '+night.sold+' sold, '+(night.overridden?'override ':'base ')+night.price+' INR'"
                    (click)="choose.emit({type,night})">
                    @if(pricing()){
                      <strong>₹{{night.price}}</strong>
                      <span [class.override]="night.overridden">{{night.overridden?'Override':'Base rate'}}</span>
                    } @else {
                    <strong>{{night.soldOut?'Sold out':night.free+' free'}}</strong>
                    <span>{{night.sold}} reserved · {{night.held}} held</span>
                    <span>{{night.blocked}} blocked</span>
                    <span>₹{{night.price}}</span>
                    @if (night.overridden) { <strong class="override">Override</strong> }
                    }
                  </button>
                </td>
              }
            </tr>
          }
        </tbody>
      </table>
    </div>
    @if (pricing() ? null : selected(); as current) {
      @let n=current.night;
      <section class="panel" aria-live="polite">
        <h2>{{current.type.name}} · {{n.date | date:'EEE, d MMM y'}}</h2>
        <p>Starting price ₹{{n.price}} @if (n.overridden) { · Override · Base ₹{{current.type.basePrice}} }
          @else { · Base rate } @if (!current.type.active) { · Inactive type }</p>
        <dl>
          <div><dt>Total</dt><dd>{{n.total}}</dd></div>
          <div><dt>Blocked</dt><dd>{{n.blocked}}</dd></div>
          <div><dt>Sellable</dt><dd>{{n.sellable}}</dd></div>
          <div><dt>Held</dt><dd>{{n.held}}</dd></div>
          <div><dt>Reserved</dt><dd>{{n.sold}}</dd></div>
          <div><dt>Free</dt><dd>{{n.free}}</dd></div>
        </dl>
      </section>
    }`
})
export class CalendarGrid {
  readonly pricing=input(false);
  readonly rows=input.required<CalendarRow[]>();
  readonly selected=input<Selection|null>(null);
  readonly choose=output<Selection>();
}
