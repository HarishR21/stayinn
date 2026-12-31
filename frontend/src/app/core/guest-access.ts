import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService, SessionInfo } from '../api';

@Injectable({providedIn:'root'})
export class GuestAccess {
  private api = inject(AuthService);
  private router = inject(Router);
  readonly session = signal<SessionInfo | null>(null);
  readonly signedIn = computed(() => !!this.session());
  readonly restricted = computed(() => this.session()?.status !== 'ACTIVE');
  readonly warning = signal(false);
  readonly canContinue = signal(false);
  private pending?: Promise<boolean>;
  private timer?: ReturnType<typeof setTimeout>;
  private generation = 0;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.timer));
  }

  clear() {
    this.generation++;
    this.pending = undefined;
    clearTimeout(this.timer);
    this.warning.set(false);
    this.session.set(null);
  }

  startSession(info:SessionInfo) {
    this.clear();
    this.observe(info);
  }

  private observe(info:SessionInfo) {
    const absolute = Date.parse(info.expiresAt!);
    const idle = Date.now() + info.idleMinutes! * 60000;
    const deadline = Math.min(idle,absolute);
    if (!Number.isFinite(deadline) || deadline <= Date.now() ||
        !['ADMIN','GUEST','PARTNER'].includes(info.role!) ||
        !(info.status === 'ACTIVE' || (info.role === 'PARTNER' &&
          ['PENDING_APPROVAL','REJECTED'].includes(info.status!)))) {
      this.clear();
      return false;
    }
    this.session.set(info);
    clearTimeout(this.timer);
    this.warning.set(false);
    this.canContinue.set(idle < absolute);
    this.timer = setTimeout(() => {
      this.warning.set(true);
      this.timer = setTimeout(() => this.expire(),Math.max(0,deadline-Date.now()));
    },Math.max(0,deadline-Date.now()-120000));
    return true;
  }

  expire() {
    this.clear();
    void this.router.navigateByUrl('/login?expired=1',{replaceUrl:true});
  }

  refresh() {
    const version = this.generation;
    return this.pending ??= firstValueFrom(this.api.currentSession())
      .then(info => version === this.generation && this.observe(info))
      .catch(() => {
        if (version === this.generation) this.clear();
        return false;
      }).finally(() => {
        if (version === this.generation) this.pending = undefined;
      });
  }

  async continueSession() {
    if (this.canContinue() && !await this.refresh()) this.expire();
  }
}

export async function tripsGuard() {
  const access=inject(GuestAccess);
  const router=inject(Router);
  if(!await access.refresh()) return router.parseUrl('/login');
  return access.session()?.role==='GUEST' || router.parseUrl('/profile');
}

export function guestGuard() {
  const router = inject(Router);
  const access = inject(GuestAccess);
  const wasSignedIn = access.signedIn();
  return access.refresh().then(active => {
    if (!active) return router.parseUrl(wasSignedIn ? '/login?expired=1' : '/');
    return !access.restricted() || router.parseUrl('/partner/application');
  });
}

export async function applicantGuard() {
  const router=inject(Router);
  const access=inject(GuestAccess);
  if (!await access.refresh()) return router.parseUrl('/login');
  return access.restricted() || router.parseUrl('/profile');
}

export async function partnerGuard() {
  const access=inject(GuestAccess);
  const router=inject(Router);
  if (!await access.refresh()) return router.parseUrl('/login');
  if (access.restricted()) return router.parseUrl('/partner/application');
  return access.session()?.role==='PARTNER' || router.parseUrl('/profile');
}

export async function privateJobsGuard() {
  const access=inject(GuestAccess);
  return await access.refresh() && access.session()?.role==='ADMIN' && access.session()?.manualJobs===true;
}

export async function adminGuard() {
  const router = inject(Router);
  const access = inject(GuestAccess);
  if (!await access.refresh()) return router.parseUrl('/login');
  return access.session()?.role==='ADMIN' || router.parseUrl('/profile');
}

export function visitorGuard() {
  const router = inject(Router);
  const access = inject(GuestAccess);
  return access.refresh().then(active => !active || router.parseUrl(access.session()?.role==='GUEST' ? '/' : access.session()?.role==='ADMIN' ? '/admin/dashboard' : '/profile'));
}
