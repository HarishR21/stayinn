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
    button.confirm { color:white; background:#a11c2a; border-radius:2rem; padding:.75rem 1rem; }
  `],
  template:`
    <button type="button" class="link error" (click)="password.reset(); error.set(''); dialog.showModal()">
      Deactivate account
    </button>
    <dialog #dialog aria-labelledby="deactivate-heading" (close)="password.reset()" (cancel)="busy() && $event.preventDefault()">
      <h2 class="font-bold text-xl" id="deactivate-heading">Deactivate your account?</h2>
      <p class="lead">You’ll be signed out on every device. Your history will be kept.
        Only an Admin can restore your access.</p>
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
