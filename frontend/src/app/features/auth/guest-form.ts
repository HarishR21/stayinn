import { Component, input, output, signal, inject, ElementRef } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators as V } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { RegistrationInput } from '../../api';

@Component({
  selector: 'guest-form',
  imports: [ReactiveFormsModule, MatButton],
  template: `
    <h1>{{partner() ? 'Register as a Partner' : 'Create your account'}}</h1>
    <p class="lead">{{partner() ? 'Verify your email and submit your business for approval. You can add hotels once approved.' : 'Book rooms, manage your trips and share reviews after checkout.'}}</p>
    <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
      @if (partner()) {
        <div>
          <label for="business">Business name</label>
          <div class="entry"><input id="business" required autocomplete="organization" maxlength="150"
            [formControl]="business" [attr.aria-invalid]="business.touched && business.invalid"
            aria-describedby="business-help" /></div>
          <small id="business-help" class="error">@if (business.touched && business.invalid) { Enter your business name. }</small>
        </div>
      }
      @for (field of fields; track field.key) {
        @let control = form.controls[field.key];
        @let invalid = control.touched && (control.invalid || (field.key === 'confirmPassword' && form.hasError('mismatch')));
        <div>
          <label [for]="field.key">{{field.label}}</label>
          <div class="entry" [class.invalid]="invalid">
            @if (field.key === 'mobile') { <span class="prefix">+91</span> }
            <input [id]="field.key" [type]="field.type === 'password' && visible() ? 'text' : field.type"
              [attr.autocomplete]="field.autocomplete" [formControlName]="field.key"
              [attr.maxlength]="field.max" [attr.inputmode]="field.key === 'mobile' ? 'numeric' : null"
              [attr.aria-invalid]="invalid" [attr.aria-describedby]="field.key+'-help'" required />
            @if (field.key === 'password') {
              <button type="button" class="link" [attr.aria-pressed]="visible()" aria-label="Show passwords"
                (click)="visible.set(!visible())">{{visible() ? 'Hide' : 'Show'}}</button>
            }
          </div>
          <small [id]="field.key+'-help'" [class.error]="invalid">
            @if (invalid || field.key === 'password') { {{field.help}} }
          </small>
        </div>
      }
      <button matButton="filled" [disabled]="busy()">{{busy() ? 'Sending…' : 'Send verification code'}}</button>
    </form>`,
  styleUrl: './auth.css'
})
export class GuestForm {
  readonly partner = input(false);
  readonly business = inject(FormBuilder).nonNullable.control('',[V.required,V.pattern(/.*\S.*/),V.maxLength(150)]);
  readonly busy = input(false);
  readonly submitted = output<RegistrationInput>();
  readonly visible = signal(false);
  private host = inject(ElementRef);
  readonly fields = [
    { key:'fullName', label:'Full name', type:'text', autocomplete:'name', max:120, help:'Enter your full name.' },
    { key:'email', label:'Email address', type:'email', autocomplete:'email', max:254, help:'Enter a valid email address.' },
    { key:'mobile', label:'Mobile number', type:'tel', autocomplete:'tel-national', max:10, help:'Enter exactly 10 digits.' },
    { key:'password', label:'Password', type:'password', autocomplete:'new-password', max:128, help:'Use 12–128 characters with uppercase, lowercase, a number and a special character.' },
    { key:'confirmPassword', label:'Confirm password', type:'password', autocomplete:'new-password', max:128, help:'Enter the same password again.' },
  ] as const;
  readonly form = inject(FormBuilder).nonNullable.group({
    fullName:['',[V.required,V.pattern(/.*\S.*/),V.maxLength(120)]],
    email:['',[V.required,V.email,V.maxLength(254)]],
    mobile:['',[V.required,V.pattern(/^[0-9]{10}$/)]],
    password:['',[V.required,V.minLength(12),V.maxLength(128),V.pattern(/^(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*[^A-Za-z0-9\s]).*$/)]],
    confirmPassword:['',V.required],
  },{validators: group => group.value.password === group.value.confirmPassword ? null : {mismatch:true}});

  submit() {
    this.form.markAllAsTouched();
    if (this.busy()) return;
    if (this.partner()) this.business.markAsTouched();
    if (this.form.valid && (!this.partner() || this.business.valid)) {
      const values = this.form.getRawValue();
      this.submitted.emit(this.partner() ? {...values,registrationType:'PARTNER',businessName:this.business.value.trim()} : values);
    }
    else setTimeout(() => this.host.nativeElement.querySelector('[aria-invalid="true"]')?.focus());
  }
}
