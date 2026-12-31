import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject, firstValueFrom, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { CatalogService, SearchPage, SearchService } from '../../api';
import { defaults, Discovery, filters } from './discovery';
import { FilterPanel } from './filters';
import { SearchBox } from './search-box';
import Results from './results';

describe('Hotel discovery',()=>{
  const shared={cityId:'c',room:['2,0','0,1'],checkIn:'2027-02-11',checkOut:'2027-02-12',
    sort:'rating,desc',page:'1',minPrice:'121.01',amenityIds:['wifi','pool']};

  function setup() {
    const params=new BehaviorSubject(convertToParamMap(shared));
    const api={searchHotels:vi.fn().mockReturnValue(of({items:[],totalElements:0}))};
    const catalog={listCities:vi.fn().mockReturnValue(of({items:[{id:'c',name:'Bay',state:'Goa'}]})),
      listAmenities:vi.fn().mockReturnValue(of({items:[{id:'wifi',name:'WiFi'}]}))};
    TestBed.configureTestingModule({providers:[provideRouter([]),
      {provide:ActivatedRoute,useValue:{queryParamMap:params,snapshot:{queryParamMap:params.value}}},
      {provide:SearchService,useValue:api},{provide:CatalogService,useValue:catalog}]});
    return {params,api,catalog,service:TestBed.inject(Discovery)};
  }

  it('uses hotel dates at the cutoff and across year boundaries',()=>{
    expect(defaults(new Date('2026-12-31T16:29:59Z')).checkIn).toBe('2026-12-31');
    expect(defaults(new Date('2026-12-31T16:30:00Z')).checkOut).toBe('2027-01-02');
  });

  it('preserves ordered rooms and decimal filters on page two',async()=>{
    const {params,service,api}=setup();
    await firstValueFrom(service.results(params.value));
    expect(api.searchHotels).toHaveBeenCalledWith('c',shared.checkIn,shared.checkOut,shared.room,
      '121.01',undefined,undefined,shared.amenityIds,'rating,desc',1);
  });

  it('includes later catalog pages',async()=>{
    const {catalog,service}=setup();
    catalog.listCities.mockReturnValueOnce(of({page:0,totalElements:51,items:[{id:'first'}]}));
    catalog.listAmenities.mockReturnValueOnce(of({page:0,totalElements:51,items:[{id:'pool'}]}));
    expect((await firstValueFrom(service.cities('bay'))).map(c=>c.id)).toEqual(['first','c']);
    expect((await firstValueFrom(service.amenities())).map(a=>a.id)).toEqual(['pool','wifi']);
  });

  it('restores city and rooms, rejects empty rooms and accepts child-only rooms',async()=>{
    setup();
    const f=TestBed.createComponent(SearchBox);
    const box=f.componentInstance;
    f.detectChanges();
    await vi.waitFor(()=>expect(box.text).toBe('Bay, Goa'));
    expect(box.guests()).toBe(3);
    box.changeDate(box.dates.checkIn);
    expect(box.departure).toBe(box.next());
    box.rooms[0].adults=0;
    box.submit();
    expect(box.error()).toContain('whole guest');
    box.rooms[0].adults=1;
    const go=vi.spyOn(TestBed.inject(Router),'navigateByUrl').mockResolvedValue(true);
    box.submit();
    expect(go).toHaveBeenCalled();
    box.lookup('other');
    box.submit();
    expect(box.error()).toContain('Select a city');
    await vi.waitFor(()=>expect(box.cities().length).toBe(1));
  });

  it('checks decimal ranges exactly and defers mobile edits until Apply',()=>{
    const {params}=setup();
    const f=TestBed.createComponent(FilterPanel);
    f.componentRef.setInput('mobile',true);
    const panel=f.componentInstance;
    const update=vi.fn();
    panel.update.subscribe(update);
    panel.toggle('pool');
    panel.toggle('gym');
    expect(update).not.toHaveBeenCalled();
    panel.draft.maxPrice='1.555';
    panel.apply();
    expect(panel.error()).toContain('decimal');
    panel.draft.maxPrice='121.00';
    panel.apply();
    expect(panel.error()).toContain('exceeds');
    panel.draft.maxPrice='121.01';
    panel.apply();
    expect(update).toHaveBeenCalledWith({...filters(params.value),maxPrice:'121.01',amenityIds:['wifi','gym']});
    panel.clear();
    expect(panel.draft.minPrice).toBe('');
  });

  it('cancels stale searches, renders exact totals and recovers after an error',()=>{
    const {api,params,service}=setup();
    const old=new Subject<SearchPage>();
    api.searchHotels.mockReturnValueOnce(old).mockReturnValueOnce(throwError(()=>({status:400})));
    const f=TestBed.createComponent(Results);
    const results=f.componentInstance;
    expect(results.loading()).toBe(true);
    expect(results.applied()).toBe(3);
    params.next(convertToParamMap({...shared,page:0}));
    expect(old.observed).toBe(false);
    expect(results.error()).toContain('Check');
    api.searchHotels.mockReturnValueOnce(of({items:[{hotelId:'h',name:'Bay',totalPrice:'13440.00',
      gst:'1440.00',recommendation:[{name:'Standard'}]}],totalElements:11,page:0}));
    service.refresh.next();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('₹13,440.00');
    expect(f.nativeElement.textContent).toContain('Standard');
    expect(results.error()).toBe('');
    const navigate=vi.spyOn(TestBed.inject(Router),'navigate').mockResolvedValue(true);
    results.apply(filters(convertToParamMap({})));
    expect(navigate).toHaveBeenCalledWith([],expect.objectContaining({queryParams:expect.objectContaining({page:0,minPrice:null})}));
    service.refresh.next();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('No matching stays');
  });
});
