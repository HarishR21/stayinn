import { Component, DestroyRef, ElementRef, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButton } from '@angular/material/button';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom, Observable } from 'rxjs';
import { AuthService, Challenge, RegistrationInput } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { resumeUrl } from '../stay/resume';
import { GuestForm } from './guest-form';

@Component({
  imports: [RouterLink, GuestForm, MatButton, ReactiveFormsModule],
  template: `
    <section class="registration">
      <div class="courtyard" aria-hidden="true"><strong>{{partner?'Open your doors to new guests.':'Your next trip starts here.'}}</strong></div>
      <div class="panel">
        @if (challenge(); as pending) {
          <h1 tabindex="-1">Check your email</h1>
          <p class="lead">Enter the six-digit code sent to <strong>{{email}}</strong>.</p>
          <form (submit)="$event.preventDefault(); verify()" novalidate>
            <div>
              <label for="code">Verification code</label>
              <input class="code" id="code" inputmode="numeric" autocomplete="one-time-code" maxlength="6"
                [formControl]="code" required aria-describedby="expiry" />
              <small id="expiry">{{remaining() ? 'Code expires in ' + remaining() + 's' : 'This code has expired. Request a new code.'}}</small>
            </div>
            <button matButton="filled" [disabled]="busy() || code.invalid || !remaining()">
              {{busy() ? 'Please wait…' : 'Verify and create account'}}
            </button>
            <button type="button" class="link" [disabled]="busy() || !!cooldown() || expired()"
              (click)="resend()">{{cooldown() ? 'Resend code in ' + cooldown() + 's' : 'Resend code'}}</button>
            <button type="button" class="link" [disabled]="busy()" (click)="restart()">Start again</button>
          </form>
          @if (expired()) { <p role="alert">Your sign-up time has ended. Please start again.</p> }
        } @else {
          <guest-form [partner]="partner" [busy]="busy()" (submitted)="register($event)" />
          <p class="mt-5 text-center">
            @if (partner) { <a class="link" routerLink="/register">Create a Guest account</a> }
            @else { <a class="link" routerLink="/register/partner">Register as a Partner</a> }
          </p>
          <p class="mt-5 text-center">Already registered? <a class="link" routerLink="/login" [queryParams]="{stay}">Sign in</a></p>
        }
        @if (notice()) { <p role="status">{{notice()}}</p> }
        @if (error()) { <p role="alert" tabindex="-1" class="error">{{error()}}</p> }
      </div>
    </section>`,
  styleUrls: ['./auth.css','./register.css']
})
export default class Register {
  readonly stay=inject(ActivatedRoute).snapshot.queryParamMap.get('stay');
  readonly partner = inject(ActivatedRoute).snapshot.data['partner'] === true;
  private access = inject(GuestAccess);
  private api = inject(AuthService);
  private router = inject(Router);
  private host = inject(ElementRef);
  challenge = signal<Challenge | null>(null);
  busy = signal(false);
  notice = signal('');
  error = signal('');
  email = '';
  code = new FormControl('', { nonNullable:true, validators:[Validators.required,Validators.pattern(/^[0-9]{6}$/)] });
  cooldown = signal(0);
  remaining = signal(0);
  expired = signal(false);

  constructor() {
    const timer = setInterval(() => this.tick(),1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  tick() {
    const pending = this.challenge();
    if (!pending) return;
    const seconds = (end:string) => Math.max(0, Math.ceil((Date.parse(end) - Date.now()) / 1000));
    this.cooldown.set(seconds(pending.resendAt!));
    this.remaining.set(seconds(pending.expiresAt!));
    this.expired.set(!seconds(pending.registrationExpiresAt!));
  }

  private async run(action:()=>Promise<void>) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.notice.set('');
    try {
      await firstValueFrom(this.api.csrf());
      await action();
    } catch (e:any) {
      this.error.set(e.error?.detail ?? 'Unable to complete the request. Please try again.');
      this.focus('[role="alert"]');
    } finally { this.busy.set(false); }
  }

  private focus(selector:string) {
    setTimeout(() => this.host.nativeElement.querySelector(selector)?.focus());
  }

  private async sent(request:Observable<Challenge>) {
    this.challenge.set(await firstValueFrom(request));
    this.tick();
    this.code.reset();
    this.focus('#code');
  }

  register(input:RegistrationInput) {
    this.email = input.email;
    return this.run(() => this.sent(this.api.registerGuest(input)));
  }

  resend() {
    return this.run(async () => {
      await this.sent(this.api.resendCode(this.challenge()!.registrationId!));
      this.notice.set('New code sent. Use the latest email.');
    });
  }

  verify() {
    if (this.code.invalid || !this.code.value || !this.remaining()) return;
    return this.run(async () => {
      const session = await firstValueFrom(this.api.verifyGuest(this.challenge()!.registrationId!, {code:this.code.value}));
      this.code.reset();
      this.api.csrf().subscribe({error:()=>{}});
      this.access.startSession(session);
      const review=resumeUrl(this.router,this.stay,!this.partner);
      await this.router.navigateByUrl(review??(this.partner ? '/partner/application' : '/'),{replaceUrl:true});
    });
  }

  restart() {
    this.challenge.set(null);
    this.notice.set('');
    this.error.set('');
    this.code.reset();
    this.focus('#fullName');
  }
}
