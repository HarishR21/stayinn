import { Router } from '@angular/router';
import { Workspace } from '../partner/workspace';
import { computed, effect, inject, Injectable, signal, untracked } from '@angular/core';
import { forkJoin, map, Subscription } from 'rxjs';
import { InboxPage, NotificationsService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Injectable({providedIn:'root'})
export class InboxStore {
  readonly workspace=inject(Workspace);
  private router=inject(Router);
  private api=inject(NotificationsService);
  private access=inject(GuestAccess);
  private fetch?:Subscription;
  private mutation?:Subscription;
  readonly current=signal<InboxPage|null>(null);
  readonly latest=signal<InboxPage|null>(null);
  readonly count=computed(()=>this.latest()?.unreadCount ?? 0);
  readonly busy=signal(false);
  readonly error=signal('');
  readonly page=signal(0);

  constructor() {
    effect(cleanup=>{
      // During resolution the session can be active before the target hotel is known.
      if(this.access.session()?.status!=='ACTIVE' || this.router.currentNavigation()) return;
      this.workspace.id();
      untracked(()=>this.load(0));
      const timer=setInterval(()=>this.load(),30000);
      cleanup(()=>{
        clearInterval(timer);
        this.fetch?.unsubscribe();
        this.mutation?.unsubscribe();
        this.current.set(null);
        this.latest.set(null);
        this.busy.set(false);
        this.error.set('');
        this.page.set(0);
      });
    });
  }

  load(page=this.page()) {
    if(this.busy() || this.access.restricted()) return;
    this.fetch?.unsubscribe();
    if(page!==this.page()) this.current.set(null);
    this.page.set(page);
    this.error.set('');
    const list=(index:number)=>this.api.notifications(index,undefined,undefined,this.workspace.id());
    const first=list(0);
    const request=page ? forkJoin({latest:first,current:list(page)}) :
      first.pipe(map(latest=>({latest,current:latest})));
    this.fetch=request.subscribe({
      next:({latest,current})=>{this.latest.set(latest);this.current.set(current);},
      error:e=>this.failed(e.status)
    });
  }

  mark(id?:string) {
    if(this.busy() || this.access.restricted()) return;
    this.fetch?.unsubscribe();
    this.busy.set(true);
    this.error.set('');
    this.mutation=(id ? this.api.markRead(id,this.workspace.id()) : this.api.markAllRead(this.workspace.id())).subscribe({
      next:()=>{this.busy.set(false);this.load();},
      error:e=>{this.busy.set(false);this.failed(e.status);}
    });
  }

  private failed(status:number) {
    if(status===401) return this.access.expire();
    if(status===403 || status===404) {
      this.latest.set(null);
      this.current.set(null);
      this.error.set('You do not have access to this inbox.');
    } else this.error.set('Could not refresh notifications. Retry to check your read status.');
  }
}
