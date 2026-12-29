import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { TitleCasePipe } from '@angular/common';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AuthService, GuestProfile } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  imports: [MatButton,TitleCasePipe],
  template: `
    <section class="max-w-lg mx-auto my-8 border border-slate-200 rounded-3xl p-6 sm:p-10 wrap-anywhere">
      @if (access.restricted()) {
        <h1>Partner account</h1>
        <p class="lead">{{access.session()?.status === 'PENDING_APPROVAL' ? 'Awaiting approval' : 'Application rejected'}}</p>
        <button matButton="filled" [disabled]="busy()" (click)="signOut()">Sign out</button>
      } @else if (profile(); as guest) {
        <h1>Your profile</h1>
        <p class="lead">{{access.session()?.role | titlecase}} account</p>
        <dl class="grid gap-2 mb-6">
          <dt class="text-sm font-semibold">Full name</dt>
          <dd class="mb-3">{{guest.fullName}}</dd>
          <dt class="text-sm font-semibold">Email address</dt>
          <dd class="mb-3">{{guest.email}} @if (guest.verified) {
            <span class="text-sm text-emerald-800 bg-emerald-50 rounded-lg px-2 py-1">Verified</span>
          }</dd>
          <dt class="text-sm font-semibold">Mobile number</dt><dd>{{guest.mobile}}</dd>
        </dl>
        <button matButton="filled" [disabled]="busy()" (click)="signOut()">Sign out</button>
      } @else if (!error()) { <p role="status">Loading profile…</p> }
      @if (error()) {
        <p role="alert" class="error">{{error()}}</p>
        @if (!profile() && !access.restricted()) { <button class="link" (click)="load()">Try again</button> }
      }
    </section>`,
  styleUrl:'./auth.css'
})
export default class Profile {
  private api = inject(AuthService);
  readonly access = inject(GuestAccess);
  private router = inject(Router);
  profile = signal<GuestProfile | null>(null);
  error = signal('');
  busy = signal(false);

  constructor() { if (!this.access.restricted()) this.load(); }

  async load() {
    this.error.set('');
    try { this.profile.set(await firstValueFrom(this.api.myProfile())); }
    catch (e:any) {
      if (e.status === 401 || e.status === 403) this.access.expire();
      else this.error.set('Unable to load your profile.');
    }
  }

  private leave() {
    this.access.clear();
    this.profile.set(null);
    void this.router.navigateByUrl('/', {replaceUrl:true});
  }

  async signOut() {
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.csrf());
      await firstValueFrom(this.api.signOut());
      this.leave();
      this.api.csrf().subscribe({error:()=>{}});
    } catch (e:any) {
      if (e.status === 401) this.leave();
      else this.error.set('Sign out failed. Please try again.');
    } finally { this.busy.set(false); }
  }
}
