import { Component, ElementRef, inject, signal } from '@angular/core';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../api';

@Component({
  imports: [RouterLink, ReactiveFormsModule, MatButton],
  templateUrl: './login.html',
  styleUrls: ['./auth.css', './register.css', './login.css']
})
export default class Login {
  private api = inject(AuthService);
  private router = inject(Router);
  private host = inject(ElementRef);
  readonly expired = inject(ActivatedRoute).snapshot.queryParamMap.has('expired');
  readonly email = new FormControl('', {nonNullable:true, validators:[Validators.required, Validators.email, Validators.maxLength(254)]});
  readonly password = new FormControl('', {nonNullable:true, validators:[Validators.required,Validators.maxLength(128)]});
  readonly visible = signal(false);
  readonly busy = signal(false);
  readonly error = signal('');

  private focus(selector: string) {
    setTimeout(() => this.host.nativeElement.querySelector(selector)?.focus());
  }

  async submit() {
    if (this.busy()) return;
    this.error.set('');
    this.email.markAsTouched();
    if (this.email.invalid) return this.focus('#email');
    this.password.markAsTouched();
    if (this.password.invalid) return this.focus('#password');
    this.busy.set(true);
    try {
      await firstValueFrom(this.api.csrf());
      await firstValueFrom(this.api.signIn({email:this.email.value, password:this.password.value}));
      this.password.reset();
      this.api.csrf().subscribe({error:()=>{}});
      await this.router.navigateByUrl('/profile',{replaceUrl:true});
    } catch (e:any) {
      this.error.set(e.error?.detail ?? 'Unable to sign in. Please try again.');
      this.focus('[role="alert"]');
    } finally { this.busy.set(false); }
  }
}
