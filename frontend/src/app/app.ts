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
  imports: [Switcher, NgTemplateOutlet, RouterLink, RouterLinkActive, RouterOutlet, NotificationBell],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly access = inject(GuestAccess);
  protected readonly workspace = inject(Workspace);
  protected readonly collapsed = signal(false);
  protected readonly portal = computed(() => {
    const session = this.access.session();
    if (session?.status !== 'ACTIVE') return null;
    return session.role === 'ADMIN' ? 'Admin' : session.role === 'PARTNER' ? 'Partner' : null;
  });
  protected readonly tools = computed(() => this.portal() === 'Admin' ? [
    ['/admin/hotel-submissions','Hotel submissions'],
    ['/admin/partner-applications','Applications'],
    ['/admin/accounts','Accounts'],
    ['/admin/catalogs','Catalogs'],
    ['/admin/coupons','Coupons'],
    ['/admin/reports','Reports'],
    ...(this.access.session()?.manualJobs ? [['/admin/jobs','Scheduled jobs']] : []),
    ['/notifications','Inbox'],
  ] : this.workspace.links());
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
