import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AuthService, PasswordChange } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { PasswordForm } from './password-form';

@Component({
  imports:[MatButton, PasswordForm, ReactiveFormsModule, RouterLink],
  styleUrls:['./auth.css','./register.css'],
  styles:['@media(min-width:851px) { .coast { background-image:url("/coastal-resort.png"); } }'],
  template: `
    <section class="registration">
      <div class="courtyard coast" aria-hidden="true"></div>
      <div class="panel">
        @if (otherSession()) {
          <h1>Password updated</h1>
          <p role="status" class="lead">This browser is still signed in to a different account.
            To use the new password, sign out from that account first.</p>
          <a class="link" routerLink="/profile">Go to current profile</a>
        } @else if (reset) {
          <h1>Choose a new password</h1>
          @if (invalid()) {
            <p class="lead" role="alert">This link is invalid or expired. Open the latest email or request a new link.</p>
            <a routerLink="/forgot-password" class="link">Request a new link</a>
          } @else {
            <p class="lead">Choose a password that’s different from your current one.</p>
            <password-form [reset]="true" [busy]="busy()" (saved)="complete($event)" />
          }
        } @else if (sent()) {
          <h1>Check your email</h1>
          <p role="status" class="lead">If an account exists, look for a reset link in your inbox.</p>
          <p>Only the latest link works. It expires in 15 minutes.</p>
          <p>If the email doesn’t arrive, check your spam folder and email address. You can try again after 60 seconds.</p>
          <button type="button" class="link" (click)="sent.set(false)">Try again</button>
        } @else {
          <h1>Forgot your password?</h1>
          <p class="lead">Enter the email you use to sign in. We’ll send you a link to reset your password.</p>
          <form (submit)="$event.preventDefault(); request()" novalidate>
            <div>
              <label for="resetEmail">Email address</label>
              <div class="entry">
                <input type="email" id="resetEmail" autocomplete="email" [formControl]="email"
                  maxlength="254" required aria-describedby="email-error" />
              </div>
              <small id="email-error" class="error">@if (email.invalid && email.touched) { Enter a valid email address. }</small>
            </div>
            <button matButton="filled" [disabled]="busy()">{{busy() ? 'Sending…' : 'Send reset link'}}</button>
          </form>
        }
        @if (error()) { <p class="error" role="alert">{{error()}}</p> }
        @if (!otherSession()) {
          <p class="mt-6 text-center"><a class="link" routerLink="/login">Back to sign in</a></p>
        }
      </div>
    </section>`
})
export default class Recovery {
  private api = inject(AuthService);
  private access = inject(GuestAccess);
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  readonly reset = this.route.snapshot.routeConfig?.path === 'reset-password';
  private token = this.route.snapshot.fragment ?? '';
  readonly invalid = signal(!/^[A-Za-z0-9_-]{43}$/.test(this.token));
  readonly busy = signal(false);
  readonly error = signal('');
  readonly sent = signal(false);
  readonly otherSession = signal(false);
  readonly email = new FormControl('',{nonNullable:true, validators:[
    Validators.required,Validators.email,Validators.maxLength(254)
  ]});

  constructor() {
    if (this.reset && this.token) {
      // Replace the token-bearing history entry, retaining the token only in this component.
      void this.router.navigateByUrl('/reset-password',{replaceUrl:true});
    }
  }

  async request() {
    this.email.markAsTouched();
    if (this.email.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.api.csrf());
      await firstValueFrom(this.api.requestPasswordReset({email:this.email.value}));
      this.sent.set(true);
    } catch (e:any) {
      this.error.set(e.status === 429 ? 'Please wait before requesting another link.' :
        'Unable to request a reset link. Please try again.');
    } finally { this.busy.set(false); }
  }

  async complete(input:PasswordChange) {
    if (this.invalid() || this.busy() || !this.token) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.api.csrf());
      await firstValueFrom(this.api.completePasswordReset({token:this.token,next:input.next}));
      this.token = '';
      this.access.clear();
      if (await this.access.refresh()) {
        this.otherSession.set(true);
        return;
      }
      await this.router.navigateByUrl('/login?changed=1',{replaceUrl:true});
    } catch (e:any) {
      if (e.error?.code === 'RESET_INVALID') {
        this.token = '';
        this.invalid.set(true);
      } else this.error.set(e.error?.detail ?? 'Unable to reset your password. Please try again.');
    } finally { this.busy.set(false); }
  }
}
