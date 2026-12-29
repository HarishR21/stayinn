import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AuthService, GuestProfile } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  imports: [MatButton],
  template: `
    <section class="max-w-lg mx-auto my-8 border border-slate-200 rounded-3xl p-6 sm:p-10 wrap-anywhere">
      <h1>Your profile</h1>
      @if (profile(); as guest) {
        <p class="lead">Guest account</p>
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
        @if (!profile()) { <button class="link" (click)="load()">Try again</button> }
      }
    </section>`,
  styleUrl:'./auth.css'
})
export default class Profile {
  private api = inject(AuthService);
  private access = inject(GuestAccess);
  private router = inject(Router);
  profile = signal<GuestProfile | null>(null);
  error = signal('');
  busy = signal(false);

  constructor() { this.load(); }

  async load() {
    this.error.set('');
    try { this.profile.set(await firstValueFrom(this.api.myProfile())); }
    catch (e:any) {
      if (e.status === 401 || e.status === 403) this.leave();
      else this.error.set('Unable to load your profile.');
    }
  }

  private leave() {
    this.access.signedIn.set(false);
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
