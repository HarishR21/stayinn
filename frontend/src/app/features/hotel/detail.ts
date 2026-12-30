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
import { Switcher } from './switcher';
import { Summary } from './summary';

@Component({
  imports:[RouterLink,DatePipe,TitleCasePipe,MatButton,FormsModule,Summary,Switcher],
  providers:[Photos],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css'],
  template:`
    <section class="directory">
      <a class="link" [routerLink]="admin?'/admin/hotel-submissions':'/partner/hotels'">{{admin?'Hotel submissions':'My hotels'}}</a>
      @if (!admin) { <hotel-switcher [current]="id"/> }
      @if (error()) { <p class="error" role="alert">{{error()}} <button class="link" (click)="load()">Refresh</button></p> }
      @if (data(); as detail) {
        @let row=detail.hotel!;
        <div class="actions">
          <h1>{{row.name}}</h1>
          <span class="badge" [class.active]="row.status==='APPROVED'">{{row.status?.replace('_',' ') | titlecase}}</span>
        </div>
        <p class="lead">{{row.businessName}} · {{row.roomCount}} rooms · Submitted {{row.submittedAt | date:'medium'}}</p>
        @if (row.reason) { <p class="error">{{row.reason}}</p> }
        @if (!admin && (row.status==='APPROVED' || row.status==='SUSPENDED')) {
          <a matButton="outlined" [routerLink]="['/partner/hotels',id,'edit']">Edit hotel</a>
        }
        @if (!admin && row.status==='REJECTED') {
          <a class="link" [routerLink]="['/partner/hotels',id,'correct']">Correct listing</a>
        }
        <listing-summary [value]="detail.listing!" [city]="row.city+', '+row.state" [names]="detail.amenityNames!"/>
        <h2>Review history</h2>
        @for (entry of detail.history; track $index) {
          <p class="my-2">{{entry.action | titlecase}} · {{entry.occurredAt | date:'medium'}} {{entry.reason}}</p>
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
  private api=inject(HotelsService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  private route=inject(ActivatedRoute);
  id=this.route.snapshot.paramMap.get('id')!;
  private revision=0;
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
      void this.load();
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
    if (this.busy() || (this.reject && (reason.length<5 || reason.length>500))) return;
    const version=this.data()!.hotel!.version!;
    this.busy.set(true);
    try {
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.reject ? this.api.rejectHotel(this.id,{version,reason}) : this.api.approveHotel(this.id,{version}));
      await this.load();
    } catch (e) { this.fail(e); }
    finally { this.busy.set(false); }
  }

  private fail(e:any) {
    this.data.set(null);
    if (e.status===401 || e.status===403) this.access.expire();
    else this.error.set(e.status===409 ? 'Listing or eligibility changed. Refresh before reviewing.' : 'Unable to complete this request.');
  }
}
