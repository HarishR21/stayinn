import { computed, inject, Injectable } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { CanActivateFn, NavigationEnd, RedirectCommand, ResolveFn, Router } from '@angular/router';
import { catchError, filter, map, of, startWith } from 'rxjs';
import { HotelDetail, HotelRow, HotelsService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

export const sections=[
  ['overview','Overview'],['front-desk','Front desk'],['rooms','Rooms & room types'],
  ['availability','Availability & rates'],['rates','Rates & pricing'],['maintenance','Maintenance']
] as const;

export function operational(row?:HotelRow){
  return row?.status==='APPROVED' || row?.status==='SUSPENDED';
}

export function landing(total:number,first?:HotelRow){
  return total===1 && first?.status==='APPROVED' ? '/partner/hotels/'+first.id+'/overview' : '/partner/dashboard';
}

export const partnerLanding:CanActivateFn=route=>{
  if(!route.queryParamMap.has('start')) return true;
  const router=inject(Router);
  return inject(HotelsService).listHotels('','',0,10).pipe(
    map(page=>router.parseUrl(landing(page.totalElements??0,page.items?.[0]))),
    catchError(()=>of(router.parseUrl('/partner/dashboard')))
  );
};

export const property:ResolveFn<HotelDetail> = route=>{
  const router=inject(Router);
  const id=route.paramMap.get('id')!;
  return inject(HotelsService).hotelDetail(id).pipe(
    map(detail=>sections.some(([key])=>key===route.url.at(-1)?.path) && !operational(detail.hotel)
      ? new RedirectCommand(router.createUrlTree(['/partner/hotels',id])) : detail),
    catchError(()=>of(new RedirectCommand(router.parseUrl('/partner/hotels?unavailable=1'))))
  );
};

@Injectable({providedIn:'root'})
export class Workspace {
  private router=inject(Router);
  private access=inject(GuestAccess);
  private route=toSignal(this.router.events.pipe(
    filter(event=>event instanceof NavigationEnd),startWith(null),
    map(()=>this.router.routerState.snapshot.root.firstChild)
  ));
  readonly hotel=computed<HotelRow|undefined>(()=> {
    const session=this.access.session();
    if(session?.role==='PARTNER' && session.status==='ACTIVE') return this.route()?.data['property']?.hotel;
    return undefined;
  });
  readonly id=computed(()=>this.hotel()?.id);
  readonly inbox=computed(()=>this.id()?'/partner/hotels/'+this.id()+'/notifications':'/notifications');
  readonly section=computed(()=>this.route()?.url[3]?.path ?? '');
  readonly links=computed(()=>{
    const row=this.hotel();
    if(!row) return [['/partner/dashboard','Dashboard'],['/partner/hotels','My hotels'],
      ['/notifications','Notifications'],['/profile','My profile']];
    const base='/partner/hotels/'+row.id;
    return [...(operational(row)?sections.filter(([key])=>key!=='rates' && key!=='maintenance').map(([key,title])=>[base+'/'+key,title]):[]),
      [base,'Hotel details'],[this.inbox(),'Notifications'],['/partner/hotels','All hotels']];
  });
}
