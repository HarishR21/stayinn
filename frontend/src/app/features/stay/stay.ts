import { Component, computed, inject, signal } from '@angular/core';
import { Reviews } from './reviews';
import { Gallery } from './gallery';
import { Picker, fromSearch } from './picker';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { GuestAccess } from '../../core/guest-access';
import { saveStay, signature, takeStay } from './resume';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Subject, catchError, startWith, switchMap } from 'rxjs';
import { HotelPage, QuoteRequest, StayQuote } from '../../api';
import { Breakdown } from './breakdown';
import { StayService } from './stay-service';

@Component({
  imports:[RouterLink,Gallery,Reviews,Picker,Breakdown],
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
  readonly search={...this.route.snapshot.queryParams,resume:null};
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
      this.authError.set('Allow storage for this tab to keep your selection during sign-in.');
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

  update(request:QuoteRequest|null){ this.requests.next(request); }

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
        this.quoteError.set('The quote was incomplete. Please check again.');
        return;
      }
      this.quote.set(value);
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
