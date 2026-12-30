import { Injectable, inject } from '@angular/core';
import { switchMap } from 'rxjs';
import { AuthService, DiscoveryService, GuestCouponsService, QuoteRequest } from '../../api';

@Injectable({providedIn:'root'})
export class StayService {
  private api=inject(DiscoveryService);
  private coupons=inject(GuestCouponsService);
  private auth=inject(AuthService);
  details(id:string) { return this.api.publishedHotel(id); }
  reviews(id:string,page:number) { return this.api.publishedReviews(id,page); }
  available(id:string,start:string,end:string,rooms:string[],amenities:string[],choices:string[]) {
    const selected=choices.flatMap((type,i)=>type?[(i+1)+':'+type]:[]);
    return this.api.stayOptions(id,start,end,rooms,amenities,selected);
  }
  preview(hotelId:string,stay:QuoteRequest,code:string) {
    return this.auth.csrf().pipe(switchMap(()=>this.coupons.previewCoupon({hotelId,stay,code})));
  }
  quote(id:string,body:QuoteRequest) {
    return this.auth.csrf().pipe(switchMap(()=>this.api.quoteStay(id,body)));
  }
}
