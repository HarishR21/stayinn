import { Rupees, StayDate, PartySize } from '../guest-display';
import { Component, computed, inject, signal, ElementRef, viewChild } from '@angular/core';
import { Reviews } from './reviews';
import { Gallery } from './gallery';
import { Picker, fromSearch } from './picker';
import { ActivatedRoute, Params, Router, RouterLink } from '@angular/router';
import { GuestAccess } from '../../core/guest-access';
import { saveStay, signature, takeStay } from './resume';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Subject, catchError, startWith, switchMap } from 'rxjs';
import { CouponPreview, HotelPage, QuoteRequest, StayQuote } from '../../api';
import { Subscription } from 'rxjs';
import { Breakdown } from './breakdown';
import { Checkout } from '../booking/checkout';
import { StayService } from './stay-service';

@Component({
  imports:[Rupees, StayDate, PartySize,RouterLink,Gallery,Reviews,Picker,Breakdown,Checkout],
  styleUrls:['../search/search.css','stay.css'],
  templateUrl:'stay.html'
})
export default class Stay {
  private api=inject(StayService);
  private route=inject(ActivatedRoute);
  readonly id=this.route.snapshot.paramMap.get('id')!;
  private router=inject(Router);
  readonly access=inject(GuestAccess);
  private saved=takeStay(this.route.snapshot.queryParamMap.get('resume'),this.id);
  readonly search:Params={...this.route.snapshot.queryParams,resume:null};
  readonly initial=this.saved?.selection??fromSearch(this.route.snapshot.queryParamMap);
  readonly authError=signal('');

  authenticate(path:'/login'|'/register'){
    const q=this.quote(),body=this.request;
    if(!q||!body) return;
    try {
      const stay=saveStay({id:this.id,search:this.search,signature:signature(q),total:q.totalPrice!,
        selection:{checkIn:body.checkIn,checkOut:body.checkOut,amenities:body.amenityIds??[],
          rooms:body.rooms.map(({adults,children})=>({adults,children})),choices:body.rooms.map(r=>r.roomTypeId)}});
      void this.router.navigate([path],{queryParams:{stay}});
    } catch {
      this.authError.set('Your browser couldn’t save your room choices. Allow site storage, then try again.');
    }
  }
  readonly hotel=signal<HotelPage|null>(null);
  readonly covers=computed(()=>this.hotel()?.gallery?.filter(g=>!g.typeId)??[]);
  readonly retry=new Subject<void>();
  readonly error=signal('');
  readonly quote=signal<StayQuote|null>(null);
  readonly loading=signal(false);
  readonly quoteError=signal('');
  private requests=new Subject<QuoteRequest|null>();
  request:QuoteRequest|null=null;

  readonly summary=viewChild<ElementRef<HTMLElement>>('summary');
  readonly guest=computed(()=>this.access.session()?.role==='GUEST' && this.access.session()?.status==='ACTIVE');
  readonly reviewing=signal(false);
  readonly applied=signal<CouponPreview|null>(null);
  readonly displayed=computed(()=>this.guest()?this.applied()?.quote??this.quote():this.quote());
  readonly couponError=signal('');
  readonly checking=signal(false);
  private preview?:Subscription;
  private untilDestroyed=takeUntilDestroyed<CouponPreview>();

  removeCoupon(){
    this.preview?.unsubscribe();
    this.checking.set(false);
    this.applied.set(null);
    this.couponError.set('');
  }

  apply(code:string){
    const body=this.request,original=this.quote();
    if(!this.guest()||!this.reviewing()||!body||!original) return;
    this.removeCoupon();
    code=code.trim();
    if(!/^[a-zA-Z0-9_-]{3,32}$/.test(code)){
      this.couponError.set('Enter one code with 3–32 letters, digits, hyphens or underscores.');
      return;
    }
    this.checking.set(true);
    this.preview=this.api.preview(this.id,body,code).pipe(this.untilDestroyed).subscribe({
      next:result=>{
        this.checking.set(false);
        const q=result.quote;
        if(!result.original||!result.discount||result.code!==code.toUpperCase()||!q?.quoteId||
           !q.totalPrice||!q.gst||q.hotelId!==this.id||q.checkIn!==body.checkIn||q.checkOut!==body.checkOut||
           q.rooms?.length!==body.rooms.length||q.rooms.some((r,i)=>r.roomTypeId!==body.rooms[i].roomTypeId||!r.nights?.length)){
          this.couponError.set('We couldn’t calculate your savings. Try applying the coupon again.');
          return;
        }
        if(signature(result.original)!==signature(original)){
          this.review();
          return;
        }
        this.applied.set(result);
      },
      error:err=>{
        this.checking.set(false);
        if(err.error?.code==='ROOMS_UNAVAILABLE'||err.status===404) this.review();
        else if(err.status===401||err.status===403) this.access.expire();
        else this.couponError.set(err.error?.detail??'Could not check this coupon. Try again.');
      }
    });
  }
  readonly previous=signal('');
  private compare=this.saved ? {signature:this.saved.signature,total:this.saved.total}:null;
  private continuing=!!this.saved;

  update(request:QuoteRequest|null){
    this.removeCoupon();
    if(this.request && !request){
      this.continuing=false;
      this.compare=null;
    }
    this.reviewing.set(false);
    this.previous.set('');
    this.authError.set('');
    this.requests.next(request);
  }

  review(){
    const current=this.quote();
    if(!this.guest()||!current||!this.request) return;
    this.compare={signature:signature(current),total:current.totalPrice!};
    this.continuing=true;
    this.update(this.request);
  }

  focusSummary(){ this.summary()?.nativeElement.focus(); }

  constructor() {
    if(this.saved) {
      void this.access.refresh();
      void this.router.navigate([],{relativeTo:this.route,queryParams:this.search,replaceUrl:true});
    }
    this.requests.pipe(switchMap(body=>{
      this.request=body;
      this.quote.set(null);
      this.quoteError.set('');
      this.loading.set(!!body);
      if(!body) return EMPTY;
      return this.api.quote(this.id,body).pipe(catchError(err=>{
        this.continuing=false;
        this.compare=null;
        this.loading.set(false);
        this.quoteError.set(err.status===409?'Sold out. Review the available room types.':
          err.status===404?'This hotel is no longer available.':'Could not verify the price. Check availability again.');
        return EMPTY;
      }));
    }),takeUntilDestroyed()).subscribe(value=>{
      this.loading.set(false);
      if(!value.quoteId || !value.totalPrice || !value.gst || !value.rooms?.length ||
        value.hotelId!==this.id || value.checkIn!==this.request?.checkIn || value.checkOut!==this.request?.checkOut ||
        value.rooms.length!==this.request?.rooms.length ||
        value.rooms.some((r,i)=>r.roomTypeId!==this.request?.rooms[i].roomTypeId||!r.nights?.length)){
        this.quoteError.set('We couldn’t calculate the full price. Please try again.');
        return;
      }
      this.quote.set(value);
      if(this.continuing){
        if(this.compare && signature(value)!==this.compare.signature) this.previous.set(this.compare.total);
        else this.reviewing.set(true);
        this.continuing=false;
        this.compare=null;
        setTimeout(()=>this.focusSummary());
      }
    });
    this.retry.pipe(startWith(undefined),switchMap(()=>{
      this.error.set('');
      return this.api.details(this.id).pipe(catchError(err=>{
        this.error.set(err.status===404?'This hotel is no longer available.':'Could not load the hotel. Please retry.');
        return EMPTY;
      }));
    }),takeUntilDestroyed()).subscribe(page=>this.hotel.set(page));
  }
}
