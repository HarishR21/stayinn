import { Component, computed, ElementRef, inject, input, output, signal, viewChild } from '@angular/core';
import { firstValueFrom, switchMap } from 'rxjs';
import { AuthService, BookingsService, MovePreview, Trip } from '../../api';

@Component({
  selector:'app-move-dates',
  styleUrls:['./trips.css'],
  template:`
    <button (click)="open()">Change dates</button>
    <dialog #modal aria-labelledby="move-title" (cancel)="cancel($event)">
      <h2 id="move-title">Change dates</h2>
      <p>Move this stay once. Your rooms, guests and number of nights stay the same.</p>
      <p>Confirmed dates {{trip().checkIn}} – {{trip().checkOut}}</p>
      <label>New check-in
        <input type="date" [disabled]="busy()" [value]="arrival()" (input)="select($any($event.target).value)">
      </label>
      <label>New check-out
        <input type="date" readonly [value]="departure()">
      </label>
      @if(!preview()){
        <button class="primary" [disabled]="busy()||!departure()||arrival()===trip().checkIn" (click)="review()">Review change</button>
      }
      @if(preview()?.plan;as p){
        <h3>Review your new stay</h3>
        <dl class="settlement">
          <dt>Original total</dt><dd>₹{{p.original?.totalPrice}}</dd>
          @if(p.coupon){
            <dt>{{p.coupon}} discount</dt><dd>₹{{p.oldDiscount}} → ₹{{p.newDiscount}}</dd>
          }
          <dt>New GST</dt><dd>₹{{p.replacement?.gst}}</dd>
          <dt>New total</dt><dd>₹{{p.replacement?.totalPrice}}</dd>
        </dl>
        @if(p.coupon && p.newDiscount==='0.00'){<p>The coupon no longer reduces this price.</p>}
        @if(p.deskBalance!=null){<p>Pay at Hotel · ₹{{p.deskBalance}} due on arrival</p>}
        @else if(p.topUp!=='0.00'){
          <p>Pay ₹{{p.topUp}} more. Your original dates remain confirmed until payment succeeds.
            Complete payment within 10 minutes and before your original check-in.</p>
        } @else if(p.refund!=='0.00'){<p>Refund ₹{{p.refund}} to your original payment after the move.</p>}
        @else {<p>No additional payment or refund.</p>}
        <label><input type="checkbox" [checked]="consent()" [disabled]="busy()"
          (change)="consent.set($any($event.target).checked)"> I accept the new dates and price</label>
        <button class="primary" [disabled]="busy()||!consent()" (click)="confirm()">
          {{p.topUp==='0.00'?'Confirm date change':'Hold dates for payment'}}
        </button>
      }
      @if(error()){<p role="alert">{{error()}}</p>}
      <button [disabled]="busy()" (click)="modal.close()">Close</button>
    </dialog>
  `
})
export class MoveDates {
  readonly trip=input.required<Trip>();
  readonly updated=output<void>();
  private api=inject(BookingsService);
  private auth=inject(AuthService);
  private modal=viewChild.required<ElementRef<HTMLDialogElement>>('modal');
  readonly busy=signal(false);
  readonly error=signal('');
  readonly arrival=signal('');
  readonly preview=signal<MovePreview|null>(null);
  readonly consent=signal(false);
  readonly departure=computed(()=>{
    const t=this.trip();
    const end=Date.parse(this.arrival())+(Date.parse(t.checkOut!)-Date.parse(t.checkIn!));
    return Number.isFinite(end)?new Date(end).toISOString().slice(0,10):'';
  });
  cancel(event:Event){ if(this.busy()) event.preventDefault(); }
  open(){
    this.select('');
    this.modal().nativeElement.showModal();
  }
  select(date:string){
    this.arrival.set(date);
    this.preview.set(null);
    this.consent.set(false);
    this.error.set('');
  }
  async confirm(){
    const previewId=this.preview()?.previewId;
    if(!previewId||!this.consent()||this.busy()) return;
    this.busy.set(true);
    try {
      await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>
        this.api.changeDates(this.trip().bookingId!,{previewId,consent:true}))));
      this.modal().nativeElement.close();
      this.updated.emit();
    } catch(e:any){
      this.select(this.arrival());
      this.error.set(e.status===409?'Availability or price changed. Review the change again.':
        'Could not confirm the move. Check My Trips before retrying.');
    } finally { this.busy.set(false); }
  }
  async review(){
    if(this.busy()||!this.departure()) return;
    this.busy.set(true);
    this.select(this.arrival());
    try {
      this.preview.set(await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>
        this.api.previewMove(this.trip().bookingId!,{arrival:this.arrival()})))));
    } catch(e:any){
      this.error.set(e.error?.detail??'Could not check availability. Choose another date or retry.');
    } finally { this.busy.set(false); }
  }
}
