import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators as V } from '@angular/forms';
import { Router } from '@angular/router';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { Application, AuthService, PartnersService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  imports:[MatButton,ReactiveFormsModule,DatePipe],
  styleUrl:'../auth/auth.css',
  template:`
    <section class="max-w-xl mx-auto my-8 border border-slate-200 rounded-3xl p-6 sm:p-10 wrap-anywhere">
      <p class="text-sm font-semibold text-blue-800 mb-3">Partner application</p>
      @if (item(); as row) {
        @if (row.reviewStatus==='REJECTED') {
          <h1>Application rejected</h1>
          <div class="my-5 rounded-xl p-4 bg-amber-50 text-amber-950">
            <h2 class="font-bold">Reason for rejection</h2>
            <p class="whitespace-pre-wrap">{{row.rejectionReason}}</p>
          </div>
          <p class="lead">Correct your details and submit again for review.</p>
          <form [formGroup]="form" (ngSubmit)="save()" novalidate>
            <label>Business name<div class="entry"><input formControlName="businessName" maxlength="150" required /></div>
              @if (invalid('businessName')) { <small class="error">Enter your business name.</small> }
            </label>
            <label>Full name<div class="entry"><input formControlName="fullName" maxlength="120" required /></div>
              @if (invalid('fullName')) { <small class="error">Enter your full name.</small> }
            </label>
            <label>Mobile number<div class="entry"><span class="prefix">+91</span>
              <input formControlName="mobile" inputmode="numeric" maxlength="10" required /></div>
              @if (invalid('mobile')) { <small class="error">Enter exactly 10 digits.</small> }
            </label>
            <p>Verified email · {{row.email}}</p>
            <button matButton="filled" [disabled]="busy()">Resubmit application</button>
          </form>
        } @else {
          <h1>Awaiting approval</h1>
          <p class="lead">An Admin will review your application. We’ll email you when a decision is ready.</p>
          <div class="bg-slate-50 p-5 rounded-xl mb-5">
            <p class="text-lg font-bold">{{row.businessName}}</p>
            <p>Submitted {{row.submittedAt | date:'medium'}}</p>
          </div>
        }
      }
      @if (busy()) { <p role="status">Please wait…</p> }
      @if (error()) { <p class="error mt-4" role="alert">{{error()}}</p> }
      <div class="flex flex-wrap justify-between mt-4">
        <button class="link" [disabled]="busy()" (click)="load()">Refresh status</button>
        <button class="link" [disabled]="busy()" (click)="logout()">Sign out</button>
      </div>
    </section>`
})
export default class PartnerApplication {
  private api=inject(PartnersService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  private router=inject(Router);
  readonly item=signal<Application|null>(null);
  readonly error=signal('');
  readonly busy=signal(false);
  readonly form=inject(FormBuilder).nonNullable.group({
    fullName:['',[V.required,V.pattern(/\S/),V.maxLength(120)]],
    businessName:['',[V.required,V.pattern(/\S/),V.maxLength(150)]],
    mobile:['',[V.required,V.pattern(/^[0-9]{10}$/)]]
  });

  constructor() { void this.load(); }

  invalid(key:keyof typeof this.form.controls) {
    const control=this.form.controls[key];
    return control.invalid && control.touched;
  }

  private async run(action:()=>Promise<void>) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try { await action(); }
    catch (e:any) {
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set(e.error?.detail ?? 'Unable to complete the request. Please try again.');
    } finally { this.busy.set(false); }
  }

  load() {
    return this.run(async()=>{
      const row=await firstValueFrom(this.api.myApplication());
      if (row.applicationId!==this.item()?.applicationId) {
        this.form.reset({fullName:row.fullName,businessName:row.businessName,mobile:row.mobile?.slice(-10)});
      }
      this.item.set(row);
    });
  }

  async save() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.item()?.reviewStatus!=='REJECTED') return;
    await this.run(async()=>{
      await firstValueFrom(this.auth.csrf());
      this.item.set(await firstValueFrom(this.api.resubmitApplication({
        applicationId:this.item()!.applicationId!,...this.form.getRawValue()
      })));
      this.form.reset();
    });
  }

  logout() {
    return this.run(async()=>{
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.auth.signOut());
      this.access.clear();
      await this.router.navigateByUrl('/',{replaceUrl:true});
    });
  }
}
