import { Component, ElementRef, inject, output, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { DeskStay, DeskPayment, DeparturePreview, FrontDeskService } from '../../api';

@Component({
  selector:'desk-departure',
  imports:[FormsModule,MatButton],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css','./desk.css'],
  templateUrl:'./departure.html',
})
export class Departure {
  private api=inject(FrontDeskService);
  private dialog=viewChild.required<ElementRef<HTMLDialogElement>>('panel');
  readonly finished=output<string>();
  readonly preview=signal<DeparturePreview|null>(null);
  readonly busy=signal(false);
  readonly error=signal('');
  readonly stay=signal<DeskStay|null>(null);
  hotel='';
  choice:boolean|null=null;
  tender:DeskPayment.MethodEnum='CASH';
  reference='';
  returned=false;

  local(time:string,zone:string) {
    return new Intl.DateTimeFormat('en-IN',{dateStyle:'medium',timeStyle:'medium',timeZone:zone}).format(new Date(time));
  }

  async open(hotel:string,stay:DeskStay) {
    if(this.busy()) return;
    this.hotel=hotel;
    this.stay.set(stay);
    this.choice=null;
    this.returned=false;
    this.reference='';
    this.tender='CASH';
    this.error.set('');
    this.preview.set(null);
    this.dialog().nativeElement.showModal();
    this.busy.set(true);
    try {
      const plan=await firstValueFrom(this.api.checkOutPreview(stay.bookingId!,hotel));
      this.preview.set(plan);
      if(plan.refundable==='0.00') this.choice=false;
    } catch {
      this.error.set('Checkout is unavailable. Close and refresh the front desk.');
    } finally { this.busy.set(false); }
  }

  manual(plan:DeparturePreview) {
    return this.choice===true && plan.method==='PAY_AT_HOTEL';
  }

  async confirm() {
    const plan=this.preview(),stay=this.stay();
    if(!plan || !stay || this.busy() || this.choice===null || (this.manual(plan) && !this.returned)) return;
    this.busy.set(true);
    try {
      const result=await firstValueFrom(this.api.checkOut(stay.bookingId!,this.hotel,{
        previewId:plan.previewId!,refundUnused:this.choice,
        manualRefund:this.manual(plan)?{method:this.tender,amount:plan.refundable!,reference:this.reference.trim()||undefined}:undefined,
      }));
      const outcome=result.refund==='0.00'?'No refund.':this.manual(plan)?
        'Desk refund recorded ₹'+result.refund+'.':'Refund requested ₹'+result.refund+'.';
      const at=result.occurredAt?' at '+this.local(result.occurredAt,plan.zone!):'';
      this.finished.emit(stay.reference+' checked out'+at+'. Nights released per room: '+result.releasedNights+
        '. '+outcome+' Retained ₹'+result.retained+'.');
    } catch(e:any) {
      this.finished.emit(e.error?.code==='PREVIEW_STALE'?
        'The preview expired or changed. Review the latest amounts. Check any manual refund already paid before confirming.':
        'Checkout could not be confirmed. Verify the stay and refund status before trying again.');
    } finally {
      this.busy.set(false);
      this.dialog().nativeElement.close();
    }
  }
}
