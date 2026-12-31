import { Injectable, effect, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { HotelsService, Page, PartnersService, Portfolio } from '../api';
import { GuestAccess } from '../core/guest-access';

@Injectable({providedIn:'root'})
export class Approvals {
  private hotels=inject(HotelsService);
  private partners=inject(PartnersService);
  private access=inject(GuestAccess);
  private router=inject(Router);
  private refresh=signal(0);
  readonly data=signal<{applications:Page|null,hotels:Portfolio|null}|null>(null);
  reload(){ this.refresh.update(v=>v+1); }

  constructor(){
    effect(cleanup=>{
      this.refresh();
      const session=this.access.session();
      if(session?.role!=='ADMIN'||session.status!=='ACTIVE'){ this.data.set(null); return; }
      if(this.router.currentNavigation()) return;
      const pending=forkJoin({
        applications:this.partners.partnerQueue('PENDING_APPROVAL','',0,10).pipe(catchError(()=>of(null))),
        hotels:this.hotels.listHotels('','PENDING_APPROVAL',0,10).pipe(catchError(()=>of(null)))
      }).subscribe(value=>this.data.set(value));
      cleanup(()=>pending.unsubscribe());
    });
  }
}
