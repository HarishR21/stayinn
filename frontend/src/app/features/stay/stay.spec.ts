import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { firstValueFrom, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, BookingsService, DiscoveryService, GuestCouponsService, StayQuote } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Picker, fromSearch } from './picker';
import { Gallery } from './gallery';
import { Reviews } from './reviews';
import { resumeUrl, saveStay, takeStay, signature } from './resume';
import { StayService } from './stay-service';
import Stay from './stay';

describe('Stay details and quote',()=>{
  const id='aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa';
  const initial=fromSearch(convertToParamMap({room:['2,0'],amenityIds:['wifi']}));
  const request={checkIn:initial.checkIn,checkOut:initial.checkOut,rooms:[{adults:2,children:0,roomTypeId:'A'}]};
  const option={roomTypeId:'A',name:'Suite',nights:[{date:request.checkIn,base:'3000.00',override:'3500.00',
    weekend:'700.00',surcharge:'630.00',reduction:'0.00',discount:'0.00',subtotal:'4830.00',
    net:'4830.00',gstPercent:12,gst:'579.60',total:'5409.60'}],totalPrice:'5409.60',gst:'579.60'};
  const quote={...request,hotelId:id,quoteId:'q',rooms:[option],totalPrice:'5409.60',gst:'579.60'};
  const saved={id,search:{page:1},selection:{...initial,choices:['A']},signature:signature(quote),total:quote.totalPrice};
  const page={profile:{id,name:'Bay'},types:[{id:'A',description:'Sea view'}],gallery:[{id:'cover'},{id:'room',typeId:'A'}]};
  function setup(resume?:string) {
    const api={preview:vi.fn(),details:vi.fn(()=>of(page)),reviews:vi.fn().mockReturnValue(of({items:[]})),
      available:vi.fn().mockReturnValue(of([{room:1,options:[option]}])),quote:vi.fn().mockReturnValue(of(quote))};
    const session=signal({role:'GUEST',status:'ACTIVE'});
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:StayService,useValue:api},
      {provide:AuthService,useValue:{}},{provide:BookingsService,useValue:{}},
      {provide:GuestAccess,useValue:{session,refresh:vi.fn(),signedIn:()=>!!session()}},
      {provide:ActivatedRoute,useValue:{snapshot:{queryParams:{page:1},paramMap:convertToParamMap({id}),
        queryParamMap:convertToParamMap(resume?{resume}:{})}}}]});
    return {api,session};
  }

  it('uses a neutral fallback for missing photos and recovers on the next photo',()=>{
    const f=TestBed.createComponent(Gallery);
    f.componentRef.setInput('label','Example');
    f.componentRef.setInput('images',[]);
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Photo unavailable');
    f.componentRef.setInput('images',[{id:'one'},{id:'two'}]);
    f.detectChanges();
    const img=f.nativeElement.querySelector('.photo img');
    img.dispatchEvent(new Event('error'));
    f.detectChanges();
    expect(img.hidden).toBe(true);
    f.componentInstance.move(1);
    f.detectChanges();
    expect(img.hidden).toBe(false);
    expect(img.getAttribute('src')).toContain('/two');
  });

  it('pages public reviews and renders feedback as plain text',()=>{
    const {api}=setup();
    const rating={firstName:'Mira',stayMonth:'December 2026',rating:4};
    api.reviews.mockReturnValueOnce(of({items:[{...rating,text:'<b>Great</b>'}],totalElements:11}))
      .mockReturnValueOnce(of({items:[rating],totalElements:11}));
    const f=TestBed.createComponent(Reviews);
    f.componentRef.setInput('id',id);
    f.detectChanges();
    const view=f.nativeElement;
    expect(view.textContent).toContain('Mira · 4 / 5');
    expect(view.textContent).toContain('December 2026');
    expect(view.textContent).toContain('<b>Great</b>');
    expect(view.querySelector('b')).toBeNull();
    expect(view.querySelector('button').textContent).toContain('Next reviews');
    view.querySelector('button').click();
    f.detectChanges();
    expect(api.reviews).toHaveBeenLastCalledWith(id,1);
    expect(view.querySelector('.feedback')).toBeNull();
    expect(view.querySelector('button').textContent).toContain('Previous reviews');
    view.querySelector('button').click();
    expect(api.reviews).toHaveBeenLastCalledWith(id,0);
  });

  it('shows the gallery and prices without selecting a type',()=>{
    const {api}=setup();
    const f=TestBed.createComponent(Stay);
    f.detectChanges();
    expect(f.componentInstance.covers()).toEqual([{id:'cover'}]);
    expect(f.nativeElement.textContent).toContain('Select Suite');
    expect(f.nativeElement.textContent).toContain('630.00');
    expect(f.nativeElement.textContent).toContain('No guest reviews yet');
    expect(api.quote).not.toHaveBeenCalled();
  });

  it('retains explicit options only and cancels outdated availability',()=>{
    const {api}=setup();
    const old=new Subject();
    api.available.mockReturnValueOnce(old);
    const f=TestBed.createComponent(Picker);
    f.componentRef.setInput('hotel',page);
    f.componentRef.setInput('initial',initial);
    const emit=vi.fn();
    const p=f.componentInstance;
    p.selection.subscribe(emit);
    f.detectChanges();
    api.available.mockReturnValueOnce(of([{room:1,selected:'A',options:[option]}]));
    p.choose(0,'A');
    expect(old.observed).toBe(false);
    expect(emit).toHaveBeenLastCalledWith({...request,amenityIds:['wifi']});
    p.check();
    expect(p.notice()).toContain('no longer');
    expect(p.stay.choices).toEqual(['']);
    p.add();
    expect(p.error()).toContain('Sold out');
    p.remove(1);
    p.stay.rooms[0].adults=0;
    p.check();
    expect(p.error()).toContain('adult');
    p.stay.checkOut=p.stay.checkIn;
    p.check();
    expect(p.error()).toContain('nights');
  });

  it('rejects stale and malformed quotes and handles a sold-out recheck',()=>{
    const {api}=setup();
    const stay=TestBed.createComponent(Stay).componentInstance;
    const old=new Subject<StayQuote>();
    api.quote.mockReturnValueOnce(old).mockReturnValueOnce(of({})).mockReturnValueOnce(throwError(()=>({status:409})));
    stay.update(request);
    stay.update(null);
    expect(old.observed).toBe(false);
    stay.update(request);
    expect(stay.quoteError()).toContain('full price');
    stay.update(request);
    expect(stay.quoteError()).toContain('Sold out');
    expect(stay.quote()).toBeNull();
  });

  for(const totalPrice of ['5600.00','5000.00']){
    it('requires renewed acceptance at '+totalPrice,()=>{
      const {api}=setup();
      const stay=TestBed.createComponent(Stay).componentInstance;
      stay.update(request);
      api.quote.mockReturnValue(of({...quote,totalPrice}));
      stay.review();
      expect(stay.previous()).toBe('5409.60');
      expect(stay.reviewing()).toBe(false);
      stay.review();
      expect(stay.reviewing()).toBe(true);
      expect(stay.previous()).toBe('');
      stay.update(null);
      expect(stay.reviewing()).toBe(false);
    });
  }

  it('binds the return to this tab, hotel and Guest role and consumes it once',()=>{
    setup();
    const router=TestBed.inject(Router);
    const token=saveStay(saved);
    expect(resumeUrl(router,'other',true)).toBeNull();
    expect(resumeUrl(router,token,true)?.toString()).toContain('/hotels/'+id);
    expect(takeStay(token,id)).toEqual(saved);
    expect(takeStay(token,id)).toBeNull();
    const partner=saveStay(saved);
    expect(resumeUrl(router,partner,false)).toBeNull();
    expect(takeStay(partner,id)).toBeNull();
    expect(takeStay(saveStay(saved),'other')).toBeNull();
  });

  it('revalidates after authentication before showing the review',()=>{
    const {api}=setup(saveStay(saved));
    vi.spyOn(TestBed.inject(Router),'navigate').mockResolvedValue(true);
    api.available.mockReturnValue(of([{room:1,selected:'A',options:[option]}]));
    const f=TestBed.createComponent(Stay);
    f.detectChanges();
    expect(api.quote).toHaveBeenCalledOnce();
    expect(f.componentInstance.reviewing()).toBe(true);
    expect(f.nativeElement.textContent).toContain('Review your stay');
    expect(f.nativeElement.textContent).toContain('Prices and availability may change');
    expect(f.nativeElement.textContent).not.toMatch(/rooms are held|quote only/i);
  });

  it('wraps gallery navigation and retries review pages',()=>{
    const {api}=setup();
    const f=TestBed.createComponent(Gallery);
    f.componentRef.setInput('images',page.gallery);
    f.componentRef.setInput('label','Hotel');
    f.detectChanges();
    f.componentInstance.move(-1);
    expect(f.componentInstance.current()?.id).toBe('room');
    f.componentInstance.move(1);
    expect(f.componentInstance.current()?.id).toBe('cover');
    api.reviews.mockReturnValueOnce(throwError(()=>({status:503})));
    const reviews=TestBed.createComponent(Reviews);
    reviews.componentRef.setInput('id',id);
    reviews.detectChanges();
    expect(reviews.componentInstance.error()).toBe(true);
    reviews.componentInstance.load(0);
    expect(reviews.componentInstance.error()).toBe(false);
  });

  it('applies, replaces and removes a coupon without losing rooms',()=>{
    const {api}=setup();
    const f=TestBed.createComponent(Stay);
    f.detectChanges();
    const stay=f.componentInstance;
    stay.update(request);
    stay.review();
    const revised={...quote,totalPrice:'0.00',gst:'0.00'};
    api.preview.mockReturnValue(of({code:'FREE',original:quote,quote:revised,discount:'4830.00'}));
    stay.apply(' free ');
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('FREE applied');
    expect(stay.displayed()).toEqual(revised);
    stay.removeCoupon();
    expect(stay.displayed()).toEqual(quote);
    stay.apply('TWO CODES');
    expect(api.preview).toHaveBeenCalledTimes(1);
    api.preview.mockReturnValue(throwError(()=>({status:409,error:{detail:'Expired'}})));
    stay.apply('OLD');
    expect(stay.couponError()).toBe('Expired');
    expect(stay.request).toEqual(request);
    expect(stay.displayed()).toEqual(quote);
  });

  it('cancels stale previews and rechecks underlying price changes',()=>{
    const {api}=setup();
    const stay=TestBed.createComponent(Stay).componentInstance;
    stay.update(request);
    stay.review();
    const pending=new Subject();
    api.preview.mockReturnValueOnce(pending).mockReturnValueOnce(of({}));
    stay.apply('SAVE');
    stay.apply('NEXT');
    expect(pending.observed).toBe(false);
    expect(stay.couponError()).toContain('savings');
    const changed={...quote,totalPrice:'5500.00'};
    api.preview.mockReturnValueOnce(of({code:'SAVE',original:changed,quote,discount:'1.00'}));
    api.quote.mockReturnValueOnce(of(changed));
    stay.apply('SAVE');
    expect(stay.previous()).toBe(quote.totalPrice);
    expect(stay.applied()).toBeNull();
    expect(stay.reviewing()).toBe(false);
    stay.review();
    api.preview.mockReturnValueOnce(pending);
    stay.apply('SAVE');
    stay.update(null);
    expect(pending.observed).toBe(false);
    expect(stay.checking()).toBe(false);
  });

  it('encodes indexed selections and obtains CSRF before the quote',async()=>{
    const api={stayOptions:vi.fn(()=>of([])),quoteStay:vi.fn(()=>of(quote)),publishedReviews:vi.fn(()=>of({})),
      publishedHotel:vi.fn(()=>of(page))};
    const csrf=new Subject();
    const coupons={previewCoupon:vi.fn(()=>of({}))};
    TestBed.configureTestingModule({providers:[{provide:DiscoveryService,useValue:api},
      {provide:GuestCouponsService,useValue:coupons},
      {provide:AuthService,useValue:{csrf:()=>csrf}}]});
    const service=TestBed.inject(StayService);
    await firstValueFrom(service.available(id,'start','end',['2,0','0,1'],[],['','A']));
    expect(api.stayOptions).toHaveBeenCalledWith(id,'start','end',['2,0','0,1'],[],['2:A']);
    const result=firstValueFrom(service.quote(id,request));
    expect(api.quoteStay).not.toHaveBeenCalled();
    csrf.next({});
    expect(await result).toEqual(quote);
    const preview=firstValueFrom(service.preview(id,request,'SAVE'));
    expect(coupons.previewCoupon).not.toHaveBeenCalled();
    csrf.next({});
    await preview;
    expect(coupons.previewCoupon).toHaveBeenCalledWith({hotelId:id,stay:request,code:'SAVE'});
    await firstValueFrom(service.details(id));
    await firstValueFrom(service.reviews(id,0));
  });
});
