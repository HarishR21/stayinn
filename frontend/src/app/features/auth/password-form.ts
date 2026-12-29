import { Component, ElementRef, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators as V } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { PasswordChange } from '../../api';

@Component({
  selector: 'password-form',
  imports: [ReactiveFormsModule, MatButton],
  styleUrl: './auth.css',
  template: `
    <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
      @if (!reset()) {
        <div>
          <label for="current">Current password</label>
          <div class="entry">
            <input id="current" formControlName="currentPassword" type="password"
              maxlength="128" autocomplete="current-password" required aria-describedby="current-help" />
          </div>
          <small class="error" id="current-help">@if (form.controls.currentPassword.touched && !form.controls.currentPassword.value) { Enter your current password. }</small>
        </div>
      }
      <div>
        <label for="new">New password</label>
        <div class="entry">
          <input id="new" formControlName="password" [type]="visible() ? 'text' : 'password'"
            maxlength="128" autocomplete="new-password" required aria-describedby="password-help" />
          <button class="link" type="button" aria-label="Show new passwords" [attr.aria-pressed]="visible()"
            (click)="visible.set(!visible())">{{visible() ? 'Hide' : 'Show'}}</button>
        </div>
        <small id="password-help" [class.error]="form.controls.password.touched && form.controls.password.invalid">
          Use 12–128 characters with uppercase, lowercase, a number and a special character.
        </small>
      </div>
      <div>
        <label for="confirm">Confirm new password</label>
        <div class="entry">
          <input id="confirm" formControlName="confirmPassword" [type]="visible() ? 'text' : 'password'"
            maxlength="128" autocomplete="new-password" required aria-describedby="confirm-help" />
        </div>
        <small id="confirm-help" class="error">@if (form.controls.confirmPassword.touched && form.hasError('mismatch')) { Passwords must match. }</small>
      </div>
      @if (!activation()) { <p class="text-sm">Changing your password signs you out on all devices.</p> }
      <button matButton="filled" [disabled]="busy()">{{busy() ? 'Saving…' : activation() ? 'Activate account' : reset() ? 'Reset password' : 'Save password'}}</button>
      @if (!reset()) {
        <button type="button" class="link" [disabled]="busy()" (click)="cancelled.emit()">Cancel</button>
      }
    </form>`
})
export class PasswordForm {
  readonly activation = input(false);
  readonly reset = input(false);
  readonly busy = input(false);
  readonly saved = output<PasswordChange>();
  readonly cancelled = output<void>();
  readonly visible = signal(false);
  private host = inject(ElementRef);
  readonly form = inject(FormBuilder).nonNullable.group({
    currentPassword:['',V.maxLength(128)],
    password:['',[V.required,V.minLength(12),V.maxLength(128),V.pattern(/^(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*[^A-Za-z0-9\s]).*$/)]],
    confirmPassword:['',V.required]
  },{validators:group=>group.value.password === group.value.confirmPassword ? null : {mismatch:true}});

  submit() {
    if (this.busy()) return;
    this.form.markAllAsTouched();
    const {currentPassword,password,confirmPassword} = this.form.getRawValue();
    const invalid = !this.reset() && !currentPassword ? '#current' :
      this.form.controls.password.invalid ? '#new' : this.form.invalid ? '#confirm' : null;
    if (invalid) return this.host.nativeElement.querySelector(invalid)?.focus();
    this.saved.emit({currentPassword,next:{password,confirmPassword}});
  }
}
