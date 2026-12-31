import { Approvals } from './features/approvals';
import { icon } from './workspace-icons';
import { AuthService } from './api';
import { firstValueFrom } from 'rxjs';
import { Workspace } from './features/partner/workspace';
import { Switcher } from './features/hotel/switcher';
import { NotificationBell } from './features/notifications/bell';
import { GuestAccess } from './core/guest-access';
import { ApiErrors } from './core/api-errors';
import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  providers:[Approvals],
  imports: [Switcher, NgTemplateOutlet, RouterLink, RouterLinkActive, RouterOutlet, NotificationBell],
  templateUrl: './app.html',
  styleUrls: ['./app.css','./workspace.css'],
})
export class App {
  protected readonly access = inject(GuestAccess);
  protected readonly workspace = inject(Workspace);
  protected readonly icon=icon;
  protected readonly collapsed=signal(this.preference());
  private preference(){
    try { return localStorage.getItem('workspace-compact')==='1'; } catch { return false; }
  }
  protected toggle(){
    this.collapsed.update(value=>!value);
    try { localStorage.setItem('workspace-compact',this.collapsed()?'1':'0'); } catch { /* storage disabled */ }
  }
  private auth=inject(AuthService);
  protected leaving=signal(false);
  protected failed=signal(false);
  protected async logout(){
    this.leaving.set(true);
    this.failed.set(false);
    try {
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.auth.signOut());
    } catch(e:any) {
      if(e.status!==401){ this.failed.set(true); return; }
    } finally { this.leaving.set(false); }
    this.access.clear();
    await this.router.navigateByUrl('/',{replaceUrl:true});
    this.auth.csrf().subscribe({error:()=>{}});
  }
  protected readonly portal = computed(() => {
    const session = this.access.session();
    if (session?.status !== 'ACTIVE') return null;
    return session.role === 'ADMIN' ? 'Admin' : session.role === 'PARTNER' ? 'Partner' : null;
  });
  protected approvals=inject(Approvals);
  protected badge(url:string){
    const data=this.approvals.data();
    if(url==='/admin/partner-applications') return data?.applications?.totalElements;
    if(url==='/admin/hotel-submissions') return data?.hotels?.totalElements;
    return undefined;
  }
  protected readonly tools = computed(() => this.portal() === 'Admin' ? [
    ['/admin/dashboard','Dashboard'],
    ['/admin/partner-applications','Partner applications'],
    ['/admin/hotel-submissions','Hotel submissions'],
    ['/admin/accounts','Accounts'],
    ['/admin/hotels','Hotels'],
    ['/admin/catalogs','Cities & amenities'],
    ['/admin/coupons','Coupons'],
    ['/admin/reports','Reports'],
    ...(this.access.session()?.manualJobs ? [['/admin/jobs','Scheduled jobs']] : []),
    ['/notifications','Notifications'],['/profile','My profile'],
  ] : this.workspace.links());
  protected group(label:string){
    const groups:Record<string,string>={
      'Overview':'Operations','Rooms & room types':'Inventory','Hotel details':'Property',
      'Dashboard':'Overview','Partner applications':'Approvals','Accounts':'Management','Reports':'Analytics',
      'Scheduled jobs':'System','Notifications':this.portal()==='Admin' && !this.access.session()?.manualJobs?'System':'',
    };
    return groups[label];
  }
  protected inventoryTab(label:string){
    return label==='Availability & rates' && ['rates','maintenance'].includes(this.workspace.section());
  }
  private router = inject(Router);
  private initial = true;

  protected pageChanged(logo: HTMLAnchorElement) {
    if (this.initial) {
      this.initial = false;
      return;
    }
    // A link in the footer can open a shorter page. Start at the new page header.
    window.scrollTo(0, 0);
    if (this.router.routerState.snapshot.root.firstChild?.routeConfig?.path === '') {
      logo.focus({preventScroll:true});
    }
  }

  constructor() { void this.access.refresh(); }
  protected readonly errors = inject(ApiErrors);
}
