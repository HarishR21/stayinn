import { Component, inject, input, OnChanges, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AvailabilityCalendar, PricingService, RatePreview } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Selection } from './calendar';
import { followingDate } from './maintenance';

@Component({
  selector:'nightly-rates',
  imports:[FormsModule,MatButton],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    <h2>Nightly rates</h2>
    <fieldset class="panel" [disabled]="loading() || !!review()">
      <legend>{{selection().type.name}} · Base ₹{{selection().type.basePrice}}</legend>
      <div class="fields">
        <label>Rate start date<input type="date" [min]="data().today" [max]="data().horizonEnd" [(ngModel)]="start"/></label>
        <label>Rate end date<input type="date" [min]="data().today" [max]="data().horizonEnd" [(ngModel)]="end"/></label>
      </div>
      <small>End date excluded. Choose nights before {{data().horizonEnd}} in {{data().zone}}.
        Existing holds and bookings keep their locked prices.</small>
      <label>Nightly price (₹)<input inputmode="decimal" [(ngModel)]="price"/></label>
      <div class="actions mt-4">
        <button matButton="filled" (click)="preview(false)">Preview rate</button>
        <button matButton="outlined" (click)="preview(true)">Preview removal</button>
      </div>
    </fieldset>
    @if (error()) { <p role="alert" class="error">{{error()}}</p> }
    @if (loading()) { <p role="status">Loading rates…</p> }
    @if (review(); as result) {
      <section class="panel" aria-label="Rate preview">
        <h3>{{removing?'Remove overrides':'Set nightly rate'}} · {{selection().type.name}}</h3>
        <div style="max-height:16rem;overflow:auto" tabindex="0">
          @for (night of result.nights; track night.date) {
            <p>{{night.date}} · {{night.overridden?'Override':'Base'}} ₹{{night.price}}
              → {{removing?'Base':'Override'}} ₹{{removing?result.basePrice:price}}</p>
          }
        </div>
        <button class="link" (click)="review.set(null)">Cancel preview</button>
      </section>
    }`
})
export class NightlyRates implements OnChanges {
  readonly selection=input.required<Selection>();
  readonly data=input.required<AvailabilityCalendar>();
  private api=inject(PricingService);
  private access=inject(GuestAccess);
  private sequence=0;
  readonly review=signal<RatePreview|null>(null);
  readonly loading=signal(false);
  readonly error=signal('');
  start='';
  end='';
  price='';
  removing=false;

  ngOnChanges() {
    ++this.sequence;
    this.review.set(null);
    this.loading.set(false);
    this.error.set('');
    this.start=this.selection().night.date!;
    this.end=followingDate(this.start);
    this.price=this.selection().night.price!;
  }

  async preview(remove:boolean) {
    if (this.loading() || this.review()) return;
    this.error.set('');
    if (!this.start || !this.end || this.start<this.data().today! ||
        this.start>=this.end || this.end>this.data().horizonEnd!) {
      this.error.set('Choose at least one night within the 180-night window.');
      return;
    }
    if (!remove && (!/^[0-9]{1,13}([.][0-9]{1,2})?$/.test(this.price) || !/[1-9]/.test(this.price))) {
      this.error.set('Enter a positive price with up to 13 digits and two decimal places.');
      return;
    }
    const seq=++this.sequence;
    this.loading.set(true);
    this.removing=remove;
    try {
      const result=await firstValueFrom(this.api.previewRates(this.selection().type.id!,this.start,this.end));
      if (seq===this.sequence) this.review.set(result);
    } catch(e:any) {
      if (seq===this.sequence) this.failure(e.status);
    } finally { if (seq===this.sequence) this.loading.set(false); }
  }

  private failure(status:number) {
    if (status===401 || status===403) this.access.expire();
    else this.error.set(status===409?'Rates or hotel details changed. Preview again.':
      'Unable to update rates. Refresh availability and check your dates.');
  }
}
