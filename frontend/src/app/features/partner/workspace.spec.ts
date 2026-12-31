import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, firstValueFrom, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { DeskPage, FrontDeskService, HotelsService, InventoryService } from '../../api';
import { portfolio } from './dashboard';
import Overview, { inventoryToday } from './overview';
import { landing, operational } from './workspace';

describe('Shared Partner workspace',()=>{
  const hotel={id:'a',status:'APPROVED'};
  it('opens a single approved property and keeps a dashboard for every other portfolio',()=>{
    expect(landing(1,hotel)).toBe('/partner/hotels/a/overview');
    expect(landing(0)).toBe('/partner/dashboard');
    expect(landing(2,hotel)).toBe('/partner/dashboard');
    for(const status of ['SUSPENDED','REJECTED','PENDING_APPROVAL']){
      expect(landing(1,{...hotel,status})).toBe('/partner/dashboard');
      expect(operational({status})).toBe(status==='SUSPENDED');
    }
  });

  it('counts a complete preview locally and queries filtered totals for larger portfolios',async()=>{
    const listHotels=vi.fn().mockReturnValue(of({items:[hotel,{status:'REJECTED'}],totalElements:2}));
    const api={listHotels} as unknown as HotelsService;
    expect((await firstValueFrom(portfolio(api))).totals).toEqual([1,0,1,0]);
    expect(listHotels).toHaveBeenCalledOnce();
    listHotels.mockImplementation((_:string,status:string)=>of({items:[hotel],
      totalElements:!status?20:status==='APPROVED'?17:1}));
    expect((await firstValueFrom(portfolio(api))).totals).toEqual([17,1,1,1]);
  });

  it('counts active rooms on the hotel calendar date alone',()=>{
    const nights=[{date:'2026-12-31',free:2,blocked:1},{date:'2027-01-01',free:25}];
    const result=inventoryToday({today:nights[0].date,types:[
      {active:true,nights},{active:false,nights},{active:true,nights:nights.slice(1)}
    ]});
    expect(result.rows).toHaveLength(1);
    expect([result.free,result.blocked]).toEqual([2,1]);
  });

  it('cancels previous hotel queues, clears stale rows and supports retry',()=>{
    const slow=new Subject<DeskPage>();
    const params=new BehaviorSubject(convertToParamMap({id:'a'}));
    const frontDesk=vi.fn().mockReturnValue(of({})).mockReturnValueOnce(slow);
    const calendar=vi.fn().mockReturnValue(of({}));
    TestBed.configureTestingModule({providers:[provideRouter([]),
      {provide:ActivatedRoute,useValue:{paramMap:params}},
      {provide:FrontDeskService,useValue:{frontDesk}},
      {provide:InventoryService,useValue:{availabilityCalendar:calendar}}]});
    const view=TestBed.createComponent(Overview).componentInstance;
    expect(slow.observed).toBe(true);
    params.next(convertToParamMap({id:'b'}));
    expect(slow.observed).toBe(false);
    expect(view.view()).toMatchObject({base:'/partner/hotels/b'});
    calendar.mockReturnValueOnce(throwError(()=>new Error()));
    view.refresh.next();
    expect(view.view()).toEqual({error:true});
    view.refresh.next();
    expect(view.view()?.error).toBe(false);
  });
});
