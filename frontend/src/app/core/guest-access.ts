import { inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../api';

@Injectable({providedIn:'root'})
export class GuestAccess {
  private api = inject(AuthService);
  readonly signedIn = signal(false);
  private pending?: Promise<boolean>;

  refresh() {
    return this.pending ??= firstValueFrom(this.api.currentSession())
      .then(session => session.role === 'GUEST' && session.status === 'ACTIVE')
      .catch(() => false)
      .then(active => {
        this.signedIn.set(active);
        this.pending = undefined;
        return active;
      });
  }
}

export function guestGuard() {
  const router = inject(Router);
  return inject(GuestAccess).refresh().then(active => active || router.parseUrl('/'));
}

export function visitorGuard() {
  const router = inject(Router);
  return inject(GuestAccess).refresh().then(active => !active || router.parseUrl('/profile'));
}
