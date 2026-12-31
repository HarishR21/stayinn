import { afterRenderEffect, Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { TitleCasePipe } from '@angular/common';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { Deactivate } from './deactivate';
import { PasswordForm } from './password-form';
import { AuthService, GuestProfile, PasswordChange } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  imports: [MatButton,TitleCasePipe,ReactiveFormsModule,PasswordForm,Deactivate],
  template: `
    <section class="account max-w-2xl mx-auto my-8 border border-slate-200 rounded-3xl p-6 sm:p-10 wrap-anywhere">
      @if (access.restricted()) {
        <h1>Partner account</h1>
        <p class="lead">{{access.session()?.status === 'PENDING_APPROVAL' ? 'Awaiting approval' : 'Application rejected'}}</p>
        <button matButton="filled" [disabled]="busy()" (click)="signOut()">Sign out</button>
      } @else if (profile(); as guest) {
        <h1>Your profile</h1>
        @if(access.session()?.role==='GUEST'){
          <p class="lead">Manage your contact details and sign-in settings.</p>
        } @else {<p class="lead">{{access.session()?.role | titlecase}} account</p>}
        <div class="overview">
          <strong>{{guest.verified?'Email verified':'Email verification pending'}}</strong>
          <p>{{access.session()?.role==='GUEST'?'Keep your phone number up to date so hotels can reach you about your stay.':'Use your account email for sign-in and password recovery.'}}</p>
        </div>
        <div class="flex items-center justify-between border-t border-slate-200 pt-4 mb-4">
          <h2 class="text-lg font-bold">Personal information</h2>
          <button class="link" aria-haspopup="dialog" [disabled]="busy()" (click)="edit()">Edit</button>
        </div>
        <dl class="grid gap-2 mb-6">
          <dt class="text-sm font-semibold">Full name</dt>
          <dd class="mb-3">{{guest.fullName}}</dd>
          <dt class="text-sm font-semibold">Email address</dt>
          <dd class="mb-3">{{guest.email}} @if (guest.verified) {
            <span class="text-sm text-emerald-800 bg-emerald-50 rounded-lg px-2 py-1">Verified</span>
          }</dd>
          <dt class="text-sm font-semibold">Mobile number</dt><dd>{{guest.mobile}}</dd>
        </dl>
        <section class="security">
          <h2 class="text-lg font-bold mb-2">Security</h2>
          <p class="text-sm text-slate-600">Use a unique password and keep email verification codes private.</p>
          <button class="link" aria-haspopup="dialog" (click)="toggleChange(true)" [disabled]="busy()">Change password</button>
        </section>
        @if (guest.id && access.session()?.role!=='ADMIN') {
          <self-deactivation [id]="guest.id" />
        }
        <dialog #editor aria-labelledby="editor-title" (cancel)="dismiss($event)">
          <h2 id="editor-title" class="text-xl font-bold mb-4">{{editing() ? 'Edit profile' : 'Change password'}}</h2>
          @if (editing()) {
            <form [formGroup]="details" (ngSubmit)="save()" novalidate>
              <div>
                <label for="fullName">Full name</label>
                <div class="entry"><input id="fullName" formControlName="fullName" autocomplete="name"
                  required maxlength="120" aria-describedby="name-help" /></div>
                @if (details.controls.fullName.invalid && details.controls.fullName.touched) {
                  <small id="name-help" class="error">Enter your full name.</small>
                }
              </div>
              <div>
                <label for="mobile">Mobile number</label>
                <div class="entry"><span class="prefix">+91</span>
                  <input id="mobile" formControlName="mobile" autocomplete="tel-national" inputmode="numeric"
                    required maxlength="10" aria-describedby="mobile-help" />
                </div>
                @if (details.controls.mobile.invalid && details.controls.mobile.touched) {
                  <small id="mobile-help" class="error">Enter exactly 10 digits.</small>
                }
              </div>
              <p class="text-sm">Email address · {{guest.email}}</p>
              <div class="grid gap-1">
                <button matButton="filled" [disabled]="busy()">{{busy() ? 'Saving…' : 'Save changes'}}</button>
                <button class="link" type="button" [disabled]="busy()" (click)="cancel()">Cancel</button>
              </div>
            </form>
          } @else if (changing()) {
            <password-form [busy]="busy()" (saved)="change($event)" (cancelled)="toggleChange(false)" />
          }
          @if (error() && (editing() || changing())) { <p role="alert" class="error">{{error()}}</p> }
        </dialog>
        @if (notice()) { <p class="my-3 text-emerald-800" role="status">{{notice()}}</p> }
        <button matButton="filled" [disabled]="busy()" (click)="signOut()">Sign out</button>
      } @else if (!error()) { <p class="guest-loading" role="status">Loading profile…</p> }
      @if (error() && !editing() && !changing()) {
        <p role="alert" class="error">{{error()}}</p>
        @if (!profile() && !access.restricted()) { <button class="link" (click)="load()">Try again</button> }
      }
    </section>`,
  styleUrl:'./auth.css',
  styles:[`
    dialog { margin:auto; width:min(92vw,30rem); max-height:90dvh; overflow:auto;
      border-radius:1.25rem; padding:clamp(1rem,4vw,2rem); color:inherit; box-shadow:var(--shadow); }
    dialog::backdrop { background:#08204288; }
  `]
})
export default class Profile {
  private api = inject(AuthService);
  readonly access = inject(GuestAccess);
  private router = inject(Router);
  profile = signal<GuestProfile | null>(null);
  error = signal('');
  busy = signal(false);

  private editor = viewChild<ElementRef<HTMLDialogElement>>('editor');
  private syncDialog = afterRenderEffect(() => {
    const dialog = this.editor()?.nativeElement;
    if (!dialog) return;
    if (this.editing() || this.changing()) {
      if (!dialog.open) dialog.showModal();
    } else if (dialog.open) dialog.close();
  });

  dismiss(event:Event) {
    event.preventDefault();
    if (this.busy()) return;
    if (this.editing()) this.cancel();
    else this.toggleChange(false);
  }

  readonly changing = signal(false);

  toggleChange(open:boolean) {
    this.error.set('');
    this.notice.set('');
    this.changing.set(open);
  }

  async change(input:PasswordChange) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.api.csrf());
      await firstValueFrom(this.api.changePassword(input));
      this.profile.set(null);
      this.access.clear();
      await this.router.navigateByUrl('/login?changed=1',{replaceUrl:true});
    } catch (e:any) {
      if (e.status === 401 || e.status === 403) this.access.expire();
      else this.error.set(e.error?.detail ?? 'Unable to change your password. Please try again.');
    } finally { this.busy.set(false); }
  }

  readonly editing = signal(false);
  readonly notice = signal('');
  readonly details = inject(FormBuilder).nonNullable.group({
    fullName:['',[Validators.required,Validators.maxLength(120),Validators.pattern(/.*\S.*/)]],
    mobile:['',[Validators.required,Validators.pattern(/^[0-9]{10}$/)]],
  });

  edit() {
    this.error.set('');
    this.notice.set('');
    const guest = this.profile()!;
    this.details.reset({fullName:guest.fullName,mobile:guest.mobile?.slice(-10)});
    this.editing.set(true);
  }

  cancel() {
    this.details.reset();
    this.editing.set(false);
    this.error.set('');
  }

  async save() {
    this.details.markAllAsTouched();
    if (this.details.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.api.csrf());
      this.profile.set(await firstValueFrom(this.api.updateProfile(this.details.getRawValue())));
      this.cancel();
      this.notice.set('Your profile has been updated.');
    } catch (e:any) {
      if (e.status === 401 || e.status === 403) this.access.expire();
      else this.error.set('Unable to save your changes. Please try again.');
    } finally { this.busy.set(false); }
  }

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
