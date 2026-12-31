import { Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, combineLatest, forkJoin, map, of, startWith, Subject, switchMap } from 'rxjs';
import { AvailabilityCalendar, FrontDeskService, InventoryService } from '../../api';

export function inventoryToday(calendar:AvailabilityCalendar){
  const rows=(calendar.types??[]).filter(t=>t.active).flatMap(type=>{
    const night=type.nights?.find(n=>n.date===calendar.today);
    return night?[{type,night}]:[];
  });
  const total=(key:'free'|'blocked')=>rows.reduce((sum,row)=>sum+(row.night[key]??0),0);
  return {rows,free:total('free'),blocked:total('blocked')};
}

@Component({
  imports:[RouterLink],
  styleUrls:['./dashboard.css','../hotel/workspace-controls.css'],
  template:`
    <div class="heading page-heading">
      <h1>Hotel overview</h1>
      <button class="refresh" (click)="refresh.next()">Refresh</button>
    </div>
    @if(view();as data){
      @if(data.error){
        <p role="alert">Unable to load this hotel's activity. Use Refresh to try again.</p>
      } @else {
        <p>{{data.calendar.today}} · {{data.calendar.zone}}</p>
        @if(data.calendar.status==='SUSPENDED'){<p role="status">Sales are suspended. Existing stays still need attention.</p>}
        <nav class="metrics" aria-label="Today's operations">
          @for(q of queues;track q[0]){
            <a [routerLink]="[data.base,'front-desk']" [queryParams]="{queue:q[0]}">
              {{q[1]}}<strong>{{data.arrivals.counts?.[q[0]]}}</strong>
            </a>
          }
          <a [routerLink]="[data.base,'availability']">Free tonight<strong>{{data.inventory.free}}</strong></a>
          <a [routerLink]="[data.base,'maintenance']">Blocked tonight<strong>{{data.inventory.blocked}}</strong></a>
        </nav>
        <div class="split">
          @for(list of [data.arrivals,data.departures];track $index){
            <section>
              <div class="heading">
                <h2>{{queues[$index][1]}} today</h2>
                <a [routerLink]="[data.base,'front-desk']" [queryParams]="{queue:queues[$index][0]}">View all →</a>
              </div>
              @for(stay of list.items?.slice(0,4);track stay.bookingId){
                <div class="row"><div><strong>{{stay.guest}}</strong><p>{{stay.reference}} · {{stay.arrival}} – {{stay.departure}}</p></div>
                  @if(stay.numbers){<span>Rooms {{stay.numbers}}</span>}
                </div>
              } @empty {<p>No {{queues[$index][1].toLowerCase()}} today.</p>}
            </section>
          }
        </div>
        <section>
          <div class="heading"><h2>Rooms tonight</h2><a [routerLink]="[data.base,'availability']">Open calendar →</a></div>
          <div class="table" tabindex="0" aria-label="Room inventory" role="region">
            <table>
              <thead><tr><th>Active room type</th><th>Total</th><th>Sold</th><th>Held</th><th>Blocked</th><th>Free</th></tr></thead>
              <tbody>
                @for(row of data.inventory.rows;track row.type.id){
                  <tr><th>{{row.type.name}}</th><td>{{row.night.total}}</td><td>{{row.night.sold}}</td>
                    <td>{{row.night.held}}</td><td>{{row.night.blocked}}</td><td><strong>{{row.night.free}}</strong></td></tr>
                } @empty {<tr><td colspan="6">No active room types for tonight.</td></tr>}
              </tbody>
            </table>
          </div>
        </section>
      }
    } @else {<p role="status">Loading hotel activity…</p>}
  `
})
export default class Overview {
  readonly queues=[['ARRIVALS','Arrivals'],['DEPARTURES','Departures'],['CURRENT','Current stays'],['BALANCES','Pending payments']];
  private desk=inject(FrontDeskService);
  private inventory=inject(InventoryService);
  readonly refresh=new Subject<void>();
  readonly view=toSignal(combineLatest([inject(ActivatedRoute).paramMap,this.refresh.pipe(startWith(undefined))]).pipe(
    switchMap(([params])=>{
      const id=params.get('id')!;
      return forkJoin({
        arrivals:this.desk.frontDesk(id,'ARRIVALS','',0),
        departures:this.desk.frontDesk(id,'DEPARTURES','',0),
        calendar:this.inventory.availabilityCalendar(id)
      }).pipe(
        map(data=>({...data,base:'/partner/hotels/'+id,inventory:inventoryToday(data.calendar),error:false as const})),
        catchError(()=>of({error:true as const})),startWith(null)
      );
    })
  ));
}
