import { Approvals } from '../approvals';
import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators as V } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AuthService, Application, Page, PartnersService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  imports:[MatButton,ReactiveFormsModule,DatePipe],
  templateUrl:'./queue.html',
  styleUrls:['../auth/auth.css','../auth/accounts.css'],
  styles:`
    .filters { grid-template-columns: 2fr .75fr 1fr; gap:1rem; }
    @media(max-width:760px) { .filters { grid-template-columns:1fr 1fr; gap:.5rem; } }
    details { font-size:.9rem; margin-top:.5rem; }
    summary { cursor:pointer; color:#0059be; font-weight:600; }
    dialog { overflow-wrap:anywhere; }
  `
})
export default class PartnerQueue {
  private approvals=inject(Approvals,{optional:true});
  private api=inject(PartnersService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  private fb=inject(FormBuilder).nonNullable;
  private dialog=viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  readonly filters=this.fb.group({search:'',status:'PENDING_APPROVAL',size:10});
  private applied=this.filters.getRawValue();
  readonly reason=this.fb.control('',[V.maxLength(500),c=>c.value.trim().length<5 ? {short:true} : null]);
  readonly result=signal<Page|null>(null);
  readonly selected=signal<Application|null>(null);
  readonly reject=signal(false);
  readonly busy=signal(false);
  readonly notice=signal('');
  readonly error=signal('');

  constructor() { void this.load(); }

  async load(page=0,apply=true) {
    if (this.busy()) return;
    if (apply) {
      this.applied=this.filters.getRawValue();
      this.notice.set('');
    }
    const {search,status,size}=this.applied;
    this.error.set('');
    this.busy.set(true);
    try {
      this.result.set(await firstValueFrom(this.api.partnerQueue(status,search.trim(),page,size)));
    } catch (e:any) {
      this.result.set(null);
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load applications. Please try again.');
    } finally { this.busy.set(false); }
  }

  open(row:Application,reject:boolean) {
    this.reason.reset();
    this.selected.set(row);
    this.reject.set(reject);
    this.error.set('');
    this.notice.set('');
    this.dialog().nativeElement.showModal();
  }

  async decide() {
    this.reason.markAsTouched();
    const id=this.selected()?.applicationId;
    if (!id || this.busy() || (this.reject() && this.reason.invalid)) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.auth.csrf());
      if (this.reject()) await firstValueFrom(this.api.rejectPartner(id,{reason:this.reason.value.trim()}));
      else await firstValueFrom(this.api.approvePartner(id));
      this.notice.set(this.reject() ? 'Application rejected.' : 'Partner approved.');
    } catch (e:any) {
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set(e.error?.detail ?? 'Unable to confirm the decision. Refresh the list.');
    } finally {
      this.busy.set(false);
      this.dialog().nativeElement.close();
      this.selected.set(null);
    }
    if (this.notice()) {
      this.approvals?.reload();
      const page=this.result()?.page ?? 0;
      await this.load(this.result()?.items?.length===1 ? Math.max(0,page-1) : page,false);
    }
  }
}
