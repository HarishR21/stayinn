import { Component, DestroyRef, ElementRef, inject, signal } from '@angular/core';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { GuestAccess } from '../../core/guest-access';
import { resumeUrl } from '../stay/resume';
import { AuthService, LoginChallenge } from '../../api';

@Component({
  imports: [RouterLink, ReactiveFormsModule, MatButton],
  templateUrl: './login.html',
  styleUrls: ['./auth.css', './register.css', './login.css']
})
export default class Login {
  readonly stay=inject(ActivatedRoute).snapshot.queryParamMap.get('stay');
  private access = inject(GuestAccess);
  private api = inject(AuthService);
  private router = inject(Router);
  private host = inject(ElementRef);
  readonly deactivated = inject(ActivatedRoute).snapshot.queryParamMap.has('deactivated');
  readonly activated = inject(ActivatedRoute).snapshot.queryParamMap.has('activated');
  readonly changed = inject(ActivatedRoute).snapshot.queryParamMap.has('changed');
  readonly expired = inject(ActivatedRoute).snapshot.queryParamMap.has('expired');
  readonly email = new FormControl('', {nonNullable:true, validators:[Validators.required, Validators.email, Validators.maxLength(254)]});
  readonly password = new FormControl('', {nonNullable:true, validators:[Validators.required,Validators.maxLength(128)]});
  readonly visible = signal(false);
  readonly busy = signal(false);
  readonly error = signal('');

  private focus(selector: string) {
    setTimeout(() => this.host.nativeElement.querySelector(selector)?.focus());
  }

  readonly otp = signal(false);
  readonly challenge = signal<LoginChallenge | null>(null);
  readonly code = new FormControl('',{nonNullable:true,validators:[Validators.required,Validators.pattern(/^[0-9]{6}$/)]});
  readonly remaining = signal(0);
  readonly cooldown = signal(0);

  constructor() {
    const timer = setInterval(() => this.tick(),1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  tick() {
    const request = this.challenge();
    if (!request) return;
    const seconds = (end:string) => Math.max(0,Math.ceil((Date.parse(end)-Date.now())/1000));
    this.remaining.set(seconds(request.expiresAt!));
    this.cooldown.set(seconds(request.resendAt!));
  }

  select(useOtp:boolean) {
    if (this.busy() || this.otp() === useOtp) return;
    this.otp.set(useOtp);
    this.password.reset();
    this.visible.set(false);
    this.resetCode();
    this.focus(useOtp ? '#otp-tab' : '#password-tab');
  }

  resetCode() {
    this.error.set('');
    this.challenge.set(null);
    this.code.reset();
  }

  async submit(resend = false) {
    if (this.busy()) return;
    this.error.set('');
    this.email.markAsTouched();
    if (this.email.invalid) return this.focus('#email');
    const current = this.challenge();
    if (!this.otp()) {
      this.password.markAsTouched();
      if (this.password.invalid) return this.focus('#password');
    } else if (resend && this.cooldown()) return;
    else if (current && !resend && (this.code.invalid || !this.remaining())) return this.focus('#code');
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.csrf());
      let session;
      if (this.otp()) {
        if (!current || resend) {
          this.challenge.set(await firstValueFrom(this.api.requestLoginCode({email:this.email.value})));
          this.code.reset();
          this.tick();
          this.focus('#code');
          return;
        }
        session=await firstValueFrom(this.api.verifyLoginCode(current.challengeId!, {code:this.code.value}));
        this.code.reset();
      } else {
        session=await firstValueFrom(this.api.signIn({email:this.email.value, password:this.password.value}));
      }
      this.password.reset();
      this.api.csrf().subscribe({error:()=>{}});
      this.access.startSession(session);
      const home=session.role==='GUEST' ? '/' : session.role==='PARTNER'
        ? (session.status==='ACTIVE' ? '/partner/dashboard?start=1' : '/partner/application') : '/admin/dashboard';
      const review=resumeUrl(this.router,this.stay,session.role==='GUEST' && session.status==='ACTIVE');
      await this.router.navigateByUrl(review??home,{replaceUrl:true});
    } catch (e:any) {
      this.error.set(e.error?.detail ?? 'Unable to sign in. Please try again.');
      this.focus('[role="alert"]');
    } finally { this.busy.set(false); }
  }
}
