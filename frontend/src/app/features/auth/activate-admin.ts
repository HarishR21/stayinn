import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AdministrationService, AuthService, PasswordChange } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { PasswordForm } from './password-form';

@Component({
  imports: [PasswordForm, ReactiveFormsModule, RouterLink],
  styleUrls: ['./auth.css','./register.css'],
  styles: ['@media(min-width:851px) { .coast { background-image:url("/coastal-resort.png"); } }'],
  template: `
    <section class="registration">
      <div class="courtyard coast" aria-hidden="true"></div>
      <div class="panel">
        @if (completed()) {
          <h1>Admin account activated</h1>
          <p role="status" class="lead">Sign out of your current account before signing in as the new Admin.</p>
          <a class="link" routerLink="/profile">Go to current profile</a>
        } @else if (invalid()) {
          <h1>Invitation unavailable</h1>
          <p class="lead" role="alert">Open your latest invitation or ask an Admin for a new link.</p>
          <a class="link" routerLink="/login">Sign in</a>
        } @else {
          <h1>Activate your Admin account</h1>
          <p class="lead">Confirm your mobile number and choose a password for StayInn.</p>
          <label for="adminMobile">Mobile number</label>
          <div class="entry">
            <span class="prefix">+91</span>
            <input id="adminMobile" [formControl]="mobile" inputmode="numeric" maxlength="10"
              autocomplete="tel-national" required aria-describedby="admin-mobile-help" />
          </div>
          <small id="admin-mobile-help" class="error mb-4">
            @if (mobile.touched && mobile.invalid) { Enter exactly 10 digits. }
          </small>
          <password-form [activation]="true" [reset]="true" [busy]="busy()" (saved)="activate($event)" />
          @if (error()) { <p role="alert" class="error">{{error()}}</p> }
        }
      </div>
    </section>`
})
export default class ActivateAdmin {
  private api = inject(AdministrationService);
  private auth = inject(AuthService);
  private access = inject(GuestAccess);
  private router = inject(Router);
  private token = inject(ActivatedRoute).snapshot.fragment ?? '';
  readonly invalid = signal(!/^[A-Za-z0-9_-]{43}$/.test(this.token));
  readonly completed = signal(false);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly mobile = new FormControl('',{nonNullable:true,validators:[Validators.pattern(/^[0-9]{10}$/),Validators.required]});

  constructor() {
    if (this.token) void this.router.navigateByUrl('/activate-admin',{replaceUrl:true});
  }

  async activate(input: PasswordChange) {
    this.mobile.markAsTouched();
    if (this.busy() || this.invalid() || !this.token || this.mobile.invalid) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.api.activateAdmin({token:this.token,mobile:this.mobile.value,next:input.next}));
      this.token = '';
      this.completed.set(true);
      if (!await this.access.refresh()) await this.router.navigateByUrl('/login?activated=1',{replaceUrl:true});
    } catch (e:any) {
      if (['INVITATION_INVALID','ACCOUNT_EXISTS'].includes(e.error?.code)) {
        this.token = '';
        this.invalid.set(true);
      } else this.error.set(e.error?.detail ?? 'Unable to activate the account. Please try again.');
    } finally { this.busy.set(false); }
  }
}
