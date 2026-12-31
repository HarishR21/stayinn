import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ReactiveFormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { Coupon, CouponPage, CouponsService, CouponTerms } from '../../api';
import { CatalogList } from '../catalog/catalog-list';

const local=(value?:string)=>value?new Date(Date.parse(value)+330*60000).toISOString().slice(0,23):'';
const instant=(value:string)=>value?new Date(value+'+05:30').toISOString():undefined;
const money=/^\d{1,13}(\.\d{1,2})?$/;
const positive=(value:string)=>money.test(value)&&/[1-9]/.test(value);

@Component({
  imports:[DatePipe,ReactiveFormsModule,MatButton],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../catalog/catalog.css'],
  styles:[`
    progress{display:block;width:min(100%,12rem);accent-color:#087963;margin-top:.55rem;height:.65rem}
    dialog { width:min(94vw,42rem); max-height:90dvh; }
    fieldset { display:grid; gap:.6rem 1rem; grid-template-columns:repeat(auto-fit,minmax(min(100%,15rem),1fr)); }
    fieldset:disabled, input:disabled { color:#52617b; }
    input[type=checkbox] { display:inline; width:auto; margin-right:.5rem; }
    dialog input,dialog select { min-width:0; max-width:100%; }
  `],
  templateUrl:'coupons.html'
})
export default class Coupons extends CatalogList<CouponPage> {
  private coupons=inject(CouponsService);
  readonly selected=signal<Coupon|null>(null);
  readonly transition=signal(false);
  readonly form=this.fb.group({
    code:'', kind:'FLAT' as CouponTerms.KindEnum, amount:'',cap:'',minimum:'',nights:'',
    startsAt:'',endsAt:'',totalLimit:'',guestLimit:'',active:false
  });

  validity(t:CouponTerms){
    const now=Date.now();
    if(t.endsAt && Date.parse(t.endsAt)<=now) return 'Expired';
    if(t.startsAt && Date.parse(t.startsAt)>now) return 'Scheduled';
    return 'Within validity period';
  }

  open(row:Coupon|null=null,transition=false) {
    this.selected.set(row);
    this.transition.set(transition);
    const t=row?.terms;
    this.form.reset({code:row?.code??'',kind:t?.kind??'FLAT',amount:t?.amount??'',cap:t?.cap??'',
      minimum:t?.minimum??'',nights:String(t?.nights??''),startsAt:local(t?.startsAt),endsAt:local(t?.endsAt),
      totalLimit:String(t?.totalLimit??''),guestLimit:String(t?.guestLimit??''),active:!!row?.active});
    this.show();
  }

  save() {
    const row=this.selected();
    if(row && this.transition()){
      const version=row.version!;
      return row.active
        ? this.commit(()=>this.coupons.deactivateCoupon(row.id!,{version}),'Coupon deactivated.')
        : this.commit(()=>this.coupons.activateCoupon(row.id!,{version}),'Coupon activated.');
    }
    const v=this.form.getRawValue();
    const error=(message:string)=>this.dialogError.set(message);
    if(!/^[a-zA-Z0-9_-]{3,32}$/.test(v.code.trim())) return error('Enter 3–32 letters, digits, hyphens or underscores.');
    if(!positive(v.amount)) return error('Enter a positive discount with up to two decimal places.');
    if(v.kind==='PERCENT' && (!positive(v.cap)||!/^0*(?:\d{1,2}(?:\.\d{1,2})?|100(?:\.0{1,2})?)$/.test(v.amount)))
      return error('Enter a percentage up to 100 and a positive maximum discount.');
    if(v.minimum&&!money.test(v.minimum)) return error('Enter a minimum spend with up to two decimal places.');
    if(v.nights&&(!/^\d+$/.test(v.nights)||+v.nights<1||+v.nights>30)) return error('Enter 1 to 30 nights.');
    if([v.totalLimit,v.guestLimit].some(n=>n&&(!/^\d+$/.test(n)||+n<1||+n>2147483647)) ||
       (v.totalLimit&&v.guestLimit&&+v.totalLimit<+v.guestLimit)) return error('Use positive whole limits. A Guest limit cannot exceed the total.');
    if(v.startsAt&&v.endsAt&&instant(v.startsAt)!>=instant(v.endsAt)!) return error('End time must follow start time.');
    const terms:CouponTerms={kind:v.kind,amount:v.amount,cap:v.kind==='PERCENT'?v.cap:undefined,
      minimum:v.minimum||undefined,nights:+v.nights||undefined,totalLimit:+v.totalLimit||undefined,
      guestLimit:+v.guestLimit||undefined,startsAt:instant(v.startsAt),endsAt:instant(v.endsAt)};
    return row
      ?this.commit(()=>this.coupons.editCoupon(row.id!,{version:row.version!,terms}),'Coupon updated.')
      :this.commit(()=>this.coupons.createCoupon({code:v.code.trim(),terms,active:v.active}),'Coupon created.');
  }
  constructor() { super(); void this.load(); }

  protected fetch(search:string,status:string,page:number,size:number) {
    return this.coupons.listCoupons(search,status||'ALL',page,size);
  }
}
