import { Component, inject, input, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AdministrationService, AuthService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  selector:'self-deactivation',
  imports:[ReactiveFormsModule],
  styleUrl:'./auth.css',
  styles:[`
    dialog { margin:auto; width:min(92vw,27rem); padding:1.5rem; border-radius:1rem; color:inherit; }
    dialog::backdrop { background:#08204288; }
    .deactivation { margin:1rem 0; padding:1.15rem; border:1px solid #f4c9cc; border-radius:1rem; background:#fff8f8; }
    .deactivation button { margin-top:.85rem; border:1px solid #bd4953; border-radius:.75rem; background:white; }
    button.confirm { color:white; background:#a11c2a; border-radius:2rem; padding:.75rem 1rem; }
  `],
  template:`
    <section class="deactivation" aria-labelledby="deactivation-title">
      <h2 id="deactivation-title" class="text-lg font-bold mb-2">Account deactivation</h2>
      <p class="text-sm text-slate-600">Deactivating your account signs you out on all devices. Your history stays on file. Contact StayInn to restore access.</p>
      <button type="button" aria-haspopup="dialog" class="link error" (click)="password.reset(); error.set(''); dialog.showModal()">
        Deactivate account
      </button>
    </section>
    <dialog #dialog aria-labelledby="deactivate-heading" (close)="password.reset()" (cancel)="!busy()">
      <h2 class="font-bold text-xl" id="deactivate-heading">Deactivate your account?</h2>
      <p class="lead">You’ll be signed out on every device. Your history will be kept.
        You’ll need to contact StayInn to restore access.</p>
      <form (submit)="$event.preventDefault(); confirm()" novalidate>
        <div>
          <label for="deactivatePassword">Current password</label>
          <div class="entry">
            <input id="deactivatePassword" type="password" [formControl]="password" autocomplete="current-password"
              maxlength="128" required aria-describedby="deactivation-error" />
          </div>
        </div>
        <p class="error" id="deactivation-error" role="alert">{{error()}}</p>
        <div class="flex flex-wrap gap-2 justify-end">
          <button class="link" type="button" [disabled]="busy()" (click)="dialog.close()">Cancel</button>
          <button class="confirm" [disabled]="busy()">{{busy()?'Deactivating…':'Confirm deactivation'}}</button>
        </div>
      </form>
    </dialog>`
})
export class Deactivate {
  readonly id = input.required<string>();
  private auth = inject(AuthService);
  private api = inject(AdministrationService);
  private access = inject(GuestAccess);
  private router = inject(Router);
  readonly password = new FormControl('',{nonNullable:true,validators:[Validators.required,Validators.maxLength(128)]});
  readonly error = signal('');
  readonly busy = signal(false);

  async confirm() {
    if (this.busy()) return;
    if (this.password.invalid) return this.error.set('Enter your current password.');
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.api.deactivateAccount(this.id(),{currentPassword:this.password.value}));
      this.access.clear();
      await this.router.navigateByUrl('/login?deactivated=1',{replaceUrl:true});
    } catch (e:any) {
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set(e.error?.detail ?? 'Unable to deactivate your account. Please try again.');
    } finally {
      this.password.reset();
      this.busy.set(false);
    }
  }
}
