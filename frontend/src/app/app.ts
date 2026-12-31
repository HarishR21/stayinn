import { NotificationBell } from './features/notifications/bell';
import { GuestAccess } from './core/guest-access';
import { ApiErrors } from './core/api-errors';
import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [NgTemplateOutlet, RouterLink, RouterLinkActive, RouterOutlet, NotificationBell],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly access = inject(GuestAccess);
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
  ] : [['/partner/hotels','My hotels'], ['/partner/hotels/new','List another hotel']]);
  constructor() { void this.access.refresh(); }
  protected readonly errors = inject(ApiErrors);
}
