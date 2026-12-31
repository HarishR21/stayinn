import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { TitleCasePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators as V } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AccountPage, AccountRow, AdministrationService, AuthService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  imports:[MatButton, ReactiveFormsModule, TitleCasePipe],
  templateUrl:'./accounts.html',
  styles:'.filters{grid-template-columns:2fr 1.3fr .9fr 1fr}@media(max-width:900px){.filters{grid-template-columns:1fr 1fr}}',
  styleUrls:['./auth.css','./accounts.css']
})
export default class Accounts {
  private api = inject(AdministrationService);
  private auth = inject(AuthService);
  private access = inject(GuestAccess);
  private fb = inject(FormBuilder).nonNullable;
  private dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private query=inject(ActivatedRoute).snapshot.queryParamMap;
  readonly filters = this.fb.group({search:'',role:this.query?.get('role')==='PARTNER'?'PARTNER':'',
    status:this.query?.get('status')==='ACTIVE'?'ACTIVE':'',size:10});
  private applied = this.filters.getRawValue();
  readonly invitation = this.fb.group({
    fullName:['',[V.required,V.pattern(/\S/),V.maxLength(120)]],
    email:['',[V.required,V.email,V.maxLength(254)]]
  });
  readonly reason = this.fb.control('',[V.required,V.pattern(/\S/),V.maxLength(500)]);
  readonly selected = signal<AccountRow|null>(null);
  readonly result = signal<AccountPage|null>(null);
  readonly busy = signal(false);
  readonly message = signal('');
  readonly error = signal('');
  readonly dialogError = signal('');

  constructor() { void this.load(); }

  async load(page=0, apply=true) {
    if (this.busy()) return;
    if (apply) {
      this.applied = this.filters.getRawValue();
      this.message.set('');
    }
    const {search,role,status,size} = this.applied;
    this.busy.set(true);
    this.error.set('');
    try {
      const data = await firstValueFrom(this.api.listAccounts(search.trim(),role || 'ALL',status,page,size));
      this.result.set(data);
    } catch (e:any) {
      this.result.set(null);
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load accounts. Please try again.');
    } finally { this.busy.set(false); }
  }

  open(row:AccountRow|null) {
    if(row?.role==='ADMIN') return;
    this.selected.set(row);
    this.invitation.reset();
    this.reason.reset();
    this.dialogError.set('');
    this.message.set('');
    this.dialog().nativeElement.showModal();
  }

  async submit() {
    const row = this.selected();
    if (this.busy()) return;
    if (!row) this.invitation.markAllAsTouched();
    else this.reason.markAsTouched();
    if (!row ? this.invitation.invalid : row.status==='ACTIVE' && this.reason.invalid) return;
    this.busy.set(true);
    this.dialogError.set('');
    try {
      await firstValueFrom(this.auth.csrf());
      if (!row) {
        await firstValueFrom(this.api.inviteAdmin(this.invitation.getRawValue()));
        this.message.set('Invitation sent. The latest link works for 24 hours.');
      } else if (row.status==='ACTIVE') {
        await firstValueFrom(this.api.deactivateAccount(row.id!,{reason:this.reason.value.trim()}));
        this.message.set('Account deactivated. All sessions have ended.');
      } else {
        await firstValueFrom(this.api.reactivateAccount(row.id!));
        this.message.set('Account reactivated. The member can sign in again.');
      }
      this.dialog().nativeElement.close();
    } catch (e:any) {
      if (e.status===401 || e.status===403) this.access.expire();
      else this.dialogError.set(e.error?.detail ?? 'Unable to save. Please try again.');
      return;
    } finally { this.busy.set(false); }
    if (row) {
      const current = this.result();
      const page = current?.page ?? 0;
      const previous = this.applied.status && current?.items?.length===1 && page>0;
      await this.load(previous ? page-1 : page,false);
    }
  }
}
