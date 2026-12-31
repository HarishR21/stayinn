import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TitleCasePipe } from '@angular/common';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, map, of, Subject, startWith, switchMap } from 'rxjs';
import { AuthService, HotelsService, Portfolio } from '../../api';
import { InboxStore } from '../notifications/inbox-store';
import { operational } from './workspace';

export const statuses=[
  ['APPROVED','Approved'],['PENDING_APPROVAL','Awaiting review'],
  ['REJECTED','Needs correction'],['SUSPENDED','Suspended']
] as const;

export function portfolio(api:HotelsService){
  return api.listHotels('','',0,10).pipe(switchMap(page=>{
    // Once the portfolio spans pages, use server totals for each status.
    const counts=statuses.map(([status])=>
      (page.totalElements??0)>(page.items?.length??0)
        ? api.listHotels('',status,0,10).pipe(map(result=>result.totalElements??0))
        : of(page.items?.filter(row=>row.status===status).length??0));
    return forkJoin(counts).pipe(map(totals=>({page,totals})));
  }));
}

@Component({
  imports:[RouterLink,TitleCasePipe],
  styleUrl:'./dashboard.css',
  template:`
    <div class="heading">
      <div><small>Partner dashboard</small>
        <h1>Welcome{{profile()?.fullName?', '+profile()?.fullName:''}}</h1>
        <p>{{data()?.page?.items?.[0]?.businessName || 'Manage your properties in one place.'}}</p>
      </div>
      <a class="primary" routerLink="/partner/hotels">Manage hotels →</a>
    </div>
    @if(error()){
      <p role="alert">Unable to load your properties. <button (click)="refresh.next()">Retry</button></p>
    } @else if(data();as view){
      @if(view.page.totalElements){
        <nav class="metrics" aria-label="Hotel status">
          <a routerLink="/partner/hotels">All hotels<strong>{{view.page.totalElements}}</strong></a>
          @for(s of statuses;track s[0]){
            <a routerLink="/partner/hotels" [queryParams]="{status:s[0]}" [class.attention]="$index>1 && view.totals[$index]">
              {{s[1]}}<strong>{{view.totals[$index]}}</strong>
            </a>
          }
        </nav>
      }
      <div class="split">
        <section>
          @if(view.page.totalElements){
            <div class="heading"><h2>Recent properties</h2><a routerLink="/partner/hotels">View all</a></div>
            @for(row of view.page.items?.slice(0,4); track row.id){
              <a class="row" [routerLink]="operational(row)?['/partner/hotels',row.id,'overview']:['/partner/hotels',row.id]">
                <img [src]="'/api/v1/images/'+row.cover" alt="" />
                <div><strong>{{row.name}}</strong><p>{{row.city}}, {{row.state}} · {{row.roomCount}} rooms</p>
                  <p>{{row.status?.replace('_',' ') | titlecase}}</p></div>
                <span>{{operational(row)?'Open hotel':row.status==='REJECTED'?'Review feedback':'Check status'}} →</span>
              </a>
            }
          } @else {
            <h2>No hotels yet</h2>
            <p>Get your first listing ready for review.</p>
            <ol><li>Gather the property address and photos.</li><li>Prepare room numbers, guest limits and rates.</li><li>Submit the listing and track approval here.</li></ol>
            <a class="primary" routerLink="/partner/hotels/new">Add hotel</a>
          }
        </section>
        <section>
          <div class="heading"><h2>Notifications</h2><a routerLink="/notifications">All updates →</a></div>
          @if(inbox.error()){<p role="alert">{{inbox.error()}} <button (click)="inbox.load()">Retry</button></p>}
          @else if(inbox.latest();as feed){
            <p>{{inbox.count()}} unread across your account</p>
            @for(item of feed.items?.slice(0,4);track item.id){
              <a class="row" [routerLink]="item.destination || '/notifications'">
                <div><p>{{item.hotelName || 'Account'}}</p>{{item.subject}}</div>
              </a>
            } @empty {<p>No notifications yet.</p>}
          } @else {<p>Loading notifications…</p>}
        </section>
      </div>
    } @else {<p role="status">Loading hotels…</p>}
  `
})
export default class Dashboard {
  readonly statuses=statuses;
  readonly operational=operational;
  readonly inbox=inject(InboxStore);
  readonly refresh=new Subject<void>();
  readonly error=signal(false);
  readonly profile=toSignal(inject(AuthService).myProfile().pipe(catchError(()=>of(null))));
  readonly data=signal<{page:Portfolio,totals:number[]}|null>(null);

  constructor(){
    const api=inject(HotelsService);
    this.refresh.pipe(startWith(undefined),switchMap(()=>{
      this.error.set(false);
      return portfolio(api).pipe(catchError(()=>of(null)));
    }),takeUntilDestroyed()).subscribe(result=>{
      this.data.set(result);
      this.error.set(!result);
    });
  }
}
