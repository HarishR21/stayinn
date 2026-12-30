import { Injectable, inject } from '@angular/core';
import { ParamMap } from '@angular/router';
import { EMPTY, expand, map, reduce } from 'rxjs';
import { CatalogService, SearchService, Amenity, City } from '../../api';

export interface Party { adults: number; children: number }
export interface Stay { cityId: string; checkIn: string; checkOut: string; room: string[] }
export interface Filters { minPrice: string; maxPrice: string; minRating: string; amenityIds: string[] }

export function dayAfter(date: string, days = 1) {
  const time = Date.parse(date+'T00:00:00Z');
  return Number.isFinite(time) ? new Date(time+days*86400000).toISOString().slice(0,10) : '';
}

export function defaults(now = new Date()) {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone:'Asia/Kolkata', year:'numeric',month:'2-digit',day:'2-digit',hour:'2-digit',hourCycle:'h23'
  }).formatToParts(now);
  const part = (type:string) => parts.find(p=>p.type===type)!.value;
  const today = [part('year'),part('month'),part('day')].join('-');
  const checkIn = part('hour') >= '22' ? dayAfter(today) : today;
  return {checkIn,checkOut:dayAfter(checkIn),last:dayAfter(today,180)};
}

export function filters(params: ParamMap): Filters {
  return {minPrice:params.get('minPrice')??'',maxPrice:params.get('maxPrice')??'',
    minRating:params.get('minRating')??'',amenityIds:params.getAll('amenityIds')};
}

@Injectable({providedIn:'root'})
export class Discovery {
  private catalog = inject(CatalogService);
  private api = inject(SearchService);

  cities(text:string) {
    return this.catalog.listCities(text,undefined,0,50).pipe(
      expand(p=>((p.page??0)+1)*50 < (p.totalElements??0)
        ? this.catalog.listCities(text,undefined,(p.page??0)+1,50) : EMPTY),
      reduce((all:City[],p)=>all.concat(p.items??[]),[]));
  }

  amenities() {
    const load = (page:number)=>this.catalog.listAmenities(undefined,undefined,undefined,page,50);
    return load(0).pipe(expand(p=>((p.page??0)+1)*50 < (p.totalElements??0) ? load((p.page??0)+1) : EMPTY),
      reduce((all:Amenity[],p)=>all.concat(p.items??[]),[]));
  }

  results(p:ParamMap) {
    const f=filters(p);
    return this.api.searchHotels(p.get('cityId')??'',p.get('checkIn')??'',p.get('checkOut')??'',
      p.getAll('room'),f.minPrice||undefined,f.maxPrice||undefined,f.minRating||undefined,
      f.amenityIds,p.get('sort')??'totalPrice,asc',Number(p.get('page')??0)).pipe(
        map(result=>({items:result.items??[],count:result.totalElements??0,page:result.page??0})));
  }
}
