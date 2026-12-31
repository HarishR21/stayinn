import { Rupees, StayDate, PartySize } from '../guest-display';
import { Component, computed, inject, input, output, signal, ElementRef, viewChild } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators as V } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom, switchMap } from 'rxjs';
import { AuthService, BookingInput, BookingsService, GuestProfile, QuoteRequest, StayQuote } from '../../api';

@Component({
  selector:'stay-checkout',
  imports:[Rupees, StayDate, PartySize,ReactiveFormsModule,MatButton,RouterLink],
  styleUrls:['../auth/auth.css','../auth/accounts.css'],
  styles:[`
    dialog { width:min(94vw,42rem); max-height:92dvh; overflow-wrap:anywhere; }
    form { margin-top:1rem; }
    .methods label { padding:.85rem; border:1px solid var(--line); border-radius:.8rem; display:flex; align-items:center; gap:.6rem; }
    .methods input { accent-color:var(--action); width:1rem; margin:0; }
    .methods label:has(input:checked) { background:var(--wash); border-color:var(--action); }
    .policy p { margin:.4rem 0; }
    .itinerary { background:var(--wash); line-height:1.8; }
    .balance h3 { font-size:1.35rem; }
    fieldset { min-width:0; }
    @media(max-width:480px){dialog{padding:1rem}.methods label{min-height:44px}input,textarea{font-size:1rem}}
    .step { color:var(--action); font-size:.86rem; font-weight:700; }
    .itinerary { margin:1rem 0; padding:1rem; border:1px solid var(--line); border-radius:.8rem; font-size:.92rem; }
    legend { font-weight:750; font-size:1.1rem; }
    .balance strong,.policy { color:var(--muted); font-size:.9rem; }
    .balance h3 { margin:.45rem 0; }
    input[readonly] { background:var(--wash); }
    input[type=checkbox] { display:inline; width:1.1rem; height:1.1rem; vertical-align:middle; margin-right:.4rem; }
    .balance { padding:1rem; background:#eef6ff; border-radius:.75rem; }
    h3 { font-size:1.1rem; font-weight:700; }
    a { color:#0059be; text-decoration:underline; }
  `],
  templateUrl:'checkout.html'
})
export class Checkout {
  readonly quote=input.required<StayQuote>();
  readonly stay=input.required<QuoteRequest>();
  readonly coupon=input<string>();
  readonly recheck=output<void>();
  readonly dialog=viewChild.required<ElementRef<HTMLDialogElement>>('checkout');
  readonly free=computed(()=>this.quote().totalPrice==='0.00');
  readonly nights=computed(()=>(Date.parse(this.stay().checkOut)-Date.parse(this.stay().checkIn))/86400000);
  readonly extra=computed(()=>this.stay().rooms.reduce((n,r)=>n+r.adults+r.children,0)-1);
  readonly profile=signal<GuestProfile|null>(null);
  readonly busy=signal(false);
  readonly message=signal('');
  readonly stale=signal(false);
  private auth=inject(AuthService);
  private api=inject(BookingsService);
  private router=inject(Router);
  readonly form=inject(FormBuilder).nonNullable.group({
    primaryName:['',[V.required,V.pattern(/\S/),V.maxLength(100)]],
    mobile:['',[V.required,V.pattern(/^\d{10}$/)]],online:false,occupants:'',requests:['',V.maxLength(500)],consent:[false,V.requiredTrue]
  });

  async open(){
    this.dialog().nativeElement.showModal();
    this.message.set('');
    this.stale.set(false);
    this.busy.set(true);
    this.profile.set(null);
    try {
      const profile=await firstValueFrom(this.auth.myProfile());
      this.profile.set(profile);
      this.form.reset({primaryName:profile.fullName??'',mobile:profile.mobile?.slice(-10)??''});
    } catch {
      this.message.set('Could not load your profile. Close this window and try again.');
    } finally { this.busy.set(false); }
  }

  private retry?:{key:string;body:string};

  async submit(){
    if(this.busy()||this.stale()||!this.profile()) return;
    const input=this.details();
    if(!input) return;
    const body=JSON.stringify(input);
    if(this.retry?.body!==body) this.retry={key:crypto.randomUUID(),body};
    const key=this.retry.key;
    this.busy.set(true);
    this.message.set('');
    try {
      const trip=await firstValueFrom(this.auth.csrf().pipe(switchMap(()=>this.api.createBooking(key,input))));
      if(!trip.bookingId) throw new Error('Missing reference');
      this.dialog().nativeElement.close();
      await this.router.navigate(['/my-trips',trip.bookingId]);
    } catch(e:any) {
      this.stale.set([400,404,409].includes(e.status));
      this.message.set(e.error?.detail??'We couldn’t confirm your booking. Check My Trips before trying again.');
    } finally { this.busy.set(false); }
  }

  details():BookingInput|undefined {
    const v=this.form.getRawValue();
    const occupants=v.occupants.split('\n').map(name=>name.trim()).filter(Boolean);
    if(this.form.invalid||!v.mobile||occupants.length>this.extra()||occupants.some(name=>name.length>100)){
      this.message.set('Check your name, 10-digit mobile number and guest names. Use up to 100 characters per name and accept the price and cancellation policy.');
      return;
    }
    return {hotelId:this.quote().hotelId!,stay:this.stay(),quoteId:this.quote().quoteId!,
      primaryName:v.primaryName.trim(),mobile:v.mobile,occupants,requests:v.requests.trim(),coupon:this.coupon(),
      method:this.free()?'ZERO_DUE':this.nights()>3||v.online?'ONLINE':'PAY_AT_HOTEL',consent:true};
  }
}
