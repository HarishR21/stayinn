import { operational } from './workspace';
import { Component, inject, signal } from '@angular/core';
import { DatePipe, TitleCasePipe } from '@angular/common';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { HotelsService, Portfolio } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  imports:[RouterLink,DatePipe,TitleCasePipe,MatButton,ReactiveFormsModule],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    <section class="directory">
      <div class="actions">
        <h1>{{directory?'Hotels':admin ? 'Hotel submissions' : 'My hotels'}}</h1>
        @if (!admin) { <a matButton="filled" routerLink="/partner/hotels/new">Add hotel</a> }
      </div>
      <p class="lead">{{directory?'Find a property, review its details or manage its listing status.':admin ? 'Review each property independently.' : 'Each hotel needs a separate review before it can appear in search.'}}</p>
      @if(unavailable){<p role="alert">That hotel could not be opened. Choose a property from your list.</p>}
      <form class="filters" [formGroup]="filters" (ngSubmit)="load()">
        <label>Find a hotel<input placeholder="Hotel, city or business" maxlength="150" formControlName="search" /></label>
        @if(!admin || directory){<label>Status<select formControlName="status">
          <option value="">All statuses</option>
          <option value="PENDING_APPROVAL">Pending approval</option>
          <option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option>
          <option value="SUSPENDED">Suspended</option>
        </select></label>} @else {<a class="link" routerLink="/admin/hotels">Browse all hotels</a>}
        <button matButton="outlined" [disabled]="busy()">Apply filters</button>
      </form>
      @if (busy()) { <p role="status">Loading hotels…</p> }
      @else if (error()) { <p role="alert" class="error">{{error()}} <button class="link" (click)="load()">Retry</button></p> }
      @else if (data(); as page) {
        @if(page.totalElements){ <p class="lead">{{page.totalElements}} {{page.totalElements===1?'property':'properties'}} · {{applied.status ? (applied.status.replace('_',' ') | titlecase) : 'All statuses'}}</p> }
        <div class="grid md:grid-cols-2 xl:grid-cols-3 gap-6">
          @for (row of page.items; track row.id) {
            <article class="card">
              <img [src]="'/api/v1/images/'+row.cover" [alt]="row.name" loading="lazy" />
              <div class="p-5">
                <span class="badge" [class.active]="row.status==='APPROVED'">{{row.status?.replace('_',' ') | titlecase}}</span>
                <h2 class="mt-3">{{row.name}}</h2>
                <p>{{row.city}}, {{row.state}}</p>
                @if (admin) { <p>{{row.businessName}}</p> }
                <p class="mt-3">{{row.typeCount}} room types · {{row.roomCount}} rooms</p>
                <small>Submitted {{row.submittedAt | date:'mediumDate'}}</small>
                @if (row.decidedAt) { <small>Reviewed {{row.decidedAt | date:'mediumDate'}}</small> }
                @if (row.reason) { <p class="error mt-2">{{row.reason}}</p> }
                <div class="actions mt-3">
                  @if(!admin && operational(row)){
                    <a matButton="filled" [routerLink]="[base,row.id,'overview']">Open hotel</a>
                  }
                  <a [routerLink]="[base,row.id]" class="link">{{directory?'Manage hotel':admin?'Review hotel':'View details'}}</a>
                  @if (!admin && row.status==='REJECTED') {
                    <a [routerLink]="[base,row.id,'correct']" class="link">Correct listing</a>
                  }
                </div>
              </div>
            </article>
          }
        </div>
        @if (!page.totalElements) {
          <div class="rounded-3xl border border-slate-200 bg-slate-50 text-center px-6 py-16">
            <h2>{{admin || applied.search || applied.status ? 'No matching hotels' : 'No hotels yet'}}</h2>
            @if(!admin && !applied.search && !applied.status) {
              <p class="lead">Start with one property. You can add more hotels after your first submission.</p>
              <ol class="setup">
                <li><strong>1. Property details</strong>Prepare the hotel address, description and cover photo.</li>
                <li><strong>2. Rooms and rates</strong>Gather room photos, capacity, amenities and nightly prices.</li>
                <li><strong>3. Review</strong>Submit the listing and track its approval here.</li>
              </ol>
              <a class="link" routerLink="/partner/hotels/new">Start your first listing →</a>
              <a class="link" routerLink="/profile">View your profile</a>
            } @else {
              <p class="lead">Try a shorter hotel name or select all statuses.</p>
            }
          </div>
        } @else {
          <div class="actions mt-5">
            <span>{{page.totalElements}} hotels · Page {{page.page!+1}}</span>
            <button class="link" [disabled]="!page.page" (click)="load(page.page!-1,false)">Previous</button>
            <button class="link" [disabled]="(page.page!+1)*page.size! >= page.totalElements!" (click)="load(page.page!+1,false)">Next</button>
          </div>
        }
      }
    </section>`
})
export default class Hotels {
  private api=inject(HotelsService);
  private access=inject(GuestAccess);
  private route=inject(ActivatedRoute).snapshot;
  readonly directory=!!this.route.data['directory'];
  readonly admin=!!this.route.data['admin'];
  readonly unavailable=!this.admin && this.route.queryParamMap?.has('unavailable');
  readonly operational=operational;
  private status=this.route.queryParamMap?.get('status')??'';
  readonly base=this.directory?'/admin/hotels':this.admin ? '/admin/hotel-submissions' : '/partner/hotels';
  readonly filters=inject(FormBuilder).nonNullable.group({search:'',status:this.admin && !this.directory?'PENDING_APPROVAL':(['APPROVED','PENDING_APPROVAL','REJECTED','SUSPENDED'].includes(this.status)?this.status:'')});
  applied=this.filters.getRawValue();
  readonly busy=signal(false);
  readonly data=signal<Portfolio|null>(null);
  readonly error=signal('');

  constructor() { void this.load(); }

  async load(page=0,apply=true) {
    if (this.busy()) return;
    if (apply) this.applied=this.filters.getRawValue();
    this.busy.set(true);
    this.error.set('');
    try {
      this.data.set(await firstValueFrom(this.api.listHotels(this.applied.search.trim(),this.applied.status,page,10)));
    } catch (e:any) {
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load hotels.');
    } finally { this.busy.set(false); }
  }
}
