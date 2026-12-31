import { Approvals } from '../approvals';
import { Component, inject, signal } from '@angular/core';
import { DatePipe, TitleCasePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AuthService, HotelDetail, HotelsService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Photos } from './photos';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Summary } from './summary';
import { Commission } from './commission';

@Component({
  imports:[RouterLink,DatePipe,TitleCasePipe,MatButton,FormsModule,Summary,Commission],
  providers:[Photos],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css'],
  template:`
    <section class="directory">
      <a class="link" [routerLink]="directory?'/admin/hotels':admin?'/admin/hotel-submissions':'/partner/hotels'">{{directory?'Hotels':admin?'Hotel submissions':'My hotels'}}</a>
      @if (error()) { <p class="error" role="alert">{{error()}} <button class="link" (click)="load()">Refresh</button></p> }
      @if (data(); as detail) {
        @let row=detail.hotel!;
        <div class="actions">
          <h1>{{row.name}}</h1>
          <span class="badge" [class.active]="row.status==='APPROVED'">{{row.status?.replace('_',' ') | titlecase}}</span>
        </div>
        <p class="lead">{{row.businessName}} · {{row.roomCount}} rooms · Submitted {{row.submittedAt | date:'medium'}}</p>
        @if(!admin && row.status==='PENDING_APPROVAL'){<p class="panel">Your listing is under review. You’ll receive a notification when a decision is made.</p>}
        @if(!admin && row.status==='SUSPENDED'){<p class="panel">New sales are paused. You can manage current stays and maintenance.</p>}
        @if (row.reason) { <p class="error">{{row.reason}}</p> }
        @if (admin) { <hotel-commission [hotelId]="id"/> }
        @if (!admin && (row.status==='APPROVED' || row.status==='SUSPENDED')) {
          <nav class="actions" aria-label="Manage this hotel">
          <a matButton="outlined" [routerLink]="['/partner/hotels',id,'edit']">Edit hotel</a>
          <a matButton="filled" [routerLink]="['/partner/hotels',id,'rooms']">Manage rooms</a>
          <a matButton="outlined" [routerLink]="['/partner/hotels',id,'availability']">Availability</a>
          <a matButton="filled" [routerLink]="['/partner/hotels',id,'front-desk']">Front desk</a>
          </nav>
        }
        @if (!admin && row.status==='REJECTED') {
          <a class="link" [routerLink]="['/partner/hotels',id,'correct']">Correct listing</a>
        }
        <listing-summary [value]="detail.listing!" [city]="row.city+', '+row.state" [names]="detail.amenityNames!"/>
        <section class="panel">
        <h2>Review history</h2>
        @for (entry of detail.history; track $index) {
          <p class="border-l-2 border-blue-200 pl-3 my-3">{{entry.action?.replace('HOTEL_','') | titlecase}} · {{entry.occurredAt | date:'medium'}} {{entry.reason}}</p>
        }
        </section>
        @if (admin && (row.status==='APPROVED' || row.status==='SUSPENDED')) {
          @let suspend=row.status==='APPROVED';
          <div class="actions mt-5">
            <button matButton="outlined" [disabled]="busy()" (click)="reason='';control.showModal()">
              {{suspend?'Suspend hotel':'Reactivate hotel'}}
            </button>
          </div>
          <dialog #control aria-labelledby="control-title">
            <h2 id="control-title">{{suspend?'Suspend':'Reactivate'}} {{row.name}}?</h2>
            <p>{{suspend?'Hide this hotel and stop new bookings. Existing stays are preserved.':
              'Make this hotel and its photos public again if the owner and city are eligible.'}}</p>
            <label>{{suspend?'Reason for suspension':'Remarks (optional)'}}
              <textarea rows="3" maxlength="500" [(ngModel)]="reason"></textarea>
            </label>
            @if (suspend) { <small>Enter 5 to 500 characters for the partner.</small> }
            <button matButton="filled" [disabled]="busy() || (suspend && reason.trim().length<5)"
              (click)="control.close();decide()">{{suspend?'Confirm suspension':'Confirm reactivation'}}</button>
            <button class="link" (click)="control.close()">Cancel</button>
          </dialog>
        }
        @if (admin && row.status==='PENDING_APPROVAL') {
          <div class="actions">
            <button matButton="filled" [disabled]="busy()" (click)="reject=false;dialog.showModal()">Approve hotel</button>
            <button matButton="outlined" [disabled]="busy()" (click)="reject=true;dialog.showModal()">Reject hotel</button>
          </div>
          <dialog #dialog aria-labelledby="decision">
            <h2 id="decision">{{reject?'Reject':'Approve'}} {{row.name}}?</h2>
            @if (reject) {
              <label>Reason for rejection<textarea maxlength="500" [(ngModel)]="reason"></textarea></label>
              <small>Enter 5 to 500 characters for the partner.</small>
            } @else { <p>This publishes the listing and its photos.</p> }
            <button matButton="filled" [disabled]="busy() || (reject && reason.trim().length<5)"
              (click)="dialog.close();decide()">{{reject?'Confirm rejection':'Confirm approval'}}</button>
            <button class="link" (click)="dialog.close()">Cancel</button>
          </dialog>
        }
      } @else if (busy()) { <p role="status">Loading listing…</p> }
    </section>`
})
export default class Detail {
  private approvals=inject(Approvals,{optional:true});
  private api=inject(HotelsService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  private route=inject(ActivatedRoute);
  id=this.route.snapshot.paramMap.get('id')!;
  private revision=0;
  readonly directory=!!this.route.snapshot.data['directory'];
  readonly admin=!!this.route.snapshot.data['admin'];
  readonly busy=signal(false);
  readonly data=signal<HotelDetail|null>(null);
  readonly error=signal('');
  reject=false;
  reason='';

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed()).subscribe(params=>{
      this.id=params.get('id') ?? this.id;
      this.reason='';
      this.reject=false;
      const property=this.route.snapshot.data['property'];
      if(property) this.data.set(property);
      else void this.load();
    });
  }

  async load() {
    const revision=++this.revision;
    this.error.set('');
    this.busy.set(true);
    this.data.set(null);
    try {
      const detail=await firstValueFrom(this.api.hotelDetail(this.id));
      if (revision===this.revision) this.data.set(detail);
    } catch (e) { if (revision===this.revision) this.fail(e); }
    finally { if (revision===this.revision) this.busy.set(false); }
  }

  async decide() {
    const reason=this.reason.trim();
    const row=this.data()?.hotel;
    if (!row || !this.admin || this.busy() || reason.length>500) return;
    const suspend=row.status==='APPROVED';
    if ((suspend || this.reject) && reason.length<5) return;
    const version=row.version!;
    const revision=this.revision;
    this.busy.set(true);
    try {
      await firstValueFrom(this.auth.csrf());
      if (revision!==this.revision) return;
      const request=suspend ? this.api.suspendHotel(this.id,{version,reason})
        : row.status==='SUSPENDED' ? this.api.reactivateHotel(this.id,{version,remarks:reason || undefined})
        : this.reject ? this.api.rejectHotel(this.id,{version,reason}) : this.api.approveHotel(this.id,{version});
      await firstValueFrom(request);
      if (revision===this.revision) {
        this.reason='';
        this.reject=false;
        this.approvals?.reload();
        await this.load();
      }
    } catch (e) { if (revision===this.revision) this.fail(e); }
    finally { if (revision===this.revision) this.busy.set(false); }
  }

  private fail(e:any) {
    this.data.set(null);
    if (e.status===401 || e.status===403) this.access.expire();
    else this.error.set(e.status===409 ? (e.error?.detail ?? 'Listing or eligibility changed. Refresh before reviewing.') : 'Unable to complete this request.');
  }
}
