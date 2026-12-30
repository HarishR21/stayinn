import { Component, inject, input, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom, switchMap } from 'rxjs';
import { AuthService, CommissionService, HotelCommission } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  selector:'hotel-commission',
  imports:[DatePipe,FormsModule,MatButton],
  styleUrls:['../auth/auth.css','./hotel.css'],
  styles:[`
    h2 { font-weight:750; font-size:1.2rem; }
    .rate { color:#0059be; font-size:1.45rem; font-weight:750; }
    p,details { margin-top:.65rem; }
    form { margin-top:1rem; }
    input { max-width:11rem; border:1px solid #839bb9; border-radius:.65rem; }
    input:focus-visible,summary:focus-visible { outline:3px solid #036ee4; outline-offset:2px; }
    summary { cursor:pointer; font-weight:650; padding:.6rem 0; }
    li { display:flex; flex-wrap:wrap; gap:.5rem 1rem; justify-content:space-between; padding:.65rem 0; border-top:1px solid #dce3ee; }
    li strong { font-variant-numeric:tabular-nums; }
  `],
  template:`
    <section class="panel" aria-labelledby="commission-title">
      <div class="actions">
        <h2 id="commission-title">Hotel commission</h2>
        @if(current();as data){<strong class="rate">{{data.rate}}%</strong>}
      </div>
      @if(current();as data){
        <p>The rate applies to new bookings on the discounted room amount before GST.
          Existing bookings keep their original rate, even if dates change.</p>
        <form (ngSubmit)="save()">
          <label for="commission">New commission (%)</label>
          <div class="actions">
            <input id="commission" name="rate" inputmode="decimal" autocomplete="off" [(ngModel)]="rate"
              (ngModelChange)="message.set('')" [disabled]="busy() || stale()" aria-describedby="rate-help"
              [attr.aria-invalid]="!valid()">
            <button matButton="filled" type="submit" [disabled]="!canSave()">Save commission</button>
          </div>
          <p id="rate-help" [class.error]="!valid()">Enter 0 to 100 with up to two decimal places. Saving notifies the hotel Partner.</p>
        </form>
        @if(data.history?.length){
          <details>
            <summary>Commission history ({{data.history?.length}})</summary>
            <ol>
              @for(entry of data.history;track entry.version){
                <li><strong>{{entry.previousRate}}% → {{entry.newRate}}%</strong>
                  <span>{{entry.actorName}} · {{entry.occurredAt | date:'medium':'UTC'}} UTC</span></li>
              }
            </ol>
          </details>
        } @else {<p>No commission changes yet.</p>}
      }
      @if(busy()){<p role="status">{{current()?'Saving commission…':'Loading commission…'}}</p>}
      @if(message()){<p role="status">{{message()}}</p>}
      @if(error()){<p class="error" role="alert">{{error()}}</p>}
      @if(!busy() && (!current() || stale())){
        <button matButton="outlined" (click)="load()">Reload commission</button>
      }
    </section>`
})
export class Commission implements OnInit {
  readonly hotelId=input.required<string>();
  private api=inject(CommissionService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  readonly current=signal<HotelCommission|null>(null);
  readonly busy=signal(false);
  readonly stale=signal(false);
  readonly message=signal('');
  readonly error=signal('');
  rate='';

  ngOnInit(){ void this.load(); }

  valid(){ return /^(?:[0-9]{1,2}(?:[.][0-9]{1,2})?|100(?:[.]0{1,2})?)$/.test(this.rate); }

  canSave(){
    if(this.busy() || this.stale() || this.current()?.version==null || !this.valid()) return false;
    const [whole,fraction='']=this.rate.split('.');
    return whole.replace(/^0(?=\d)/,'')+'.'+fraction.padEnd(2,'0')!==this.current()?.rate;
  }

  private accept(data:HotelCommission){
    if(data.version==null || !data.rate) throw new Error('Incomplete commission');
    this.current.set(data);
    this.rate=data.rate;
    this.stale.set(false);
  }

  async load(){
    if(this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try { this.accept(await firstValueFrom(this.api.getCommission(this.hotelId()))); }
    catch(e){ this.fail(e,'Unable to load commission.'); }
    finally { this.busy.set(false); }
  }

  async save(){
    if(!this.canSave()) return;
    const id=this.hotelId(),edit={version:this.current()!.version!,rate:this.rate};
    this.busy.set(true);
    this.error.set('');
    this.message.set('');
    try {
      this.accept(await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>this.api.updateCommission(id,edit)))));
      this.message.set('Commission updated for new bookings.');
    } catch(e){ this.fail(e,'Could not save commission. Please try again.'); }
    finally { this.busy.set(false); }
  }

  private fail(e:any,fallback:string){
    if(e.status===401 || e.status===403) this.access.expire();
    if(e.status===409) this.stale.set(true);
    this.error.set(e.status===409?'Another Admin changed this rate. Reload before editing.':fallback);
  }
}
