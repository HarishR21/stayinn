import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, AvailabilityCalendar, BlockHistory, HotelsService, InventoryService, PricingService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import AvailabilityPage from './availability';
import { followingDate, MaintenancePanel } from './maintenance';

describe('Availability and maintenance',()=>{
  const today='2028-02-28';
  const rows=Array.from({length:30},(_,i)=>({
    date:new Date(Date.UTC(2028,1,28+i)).toISOString().slice(0,10),
    total:3,blocked:1,sellable:2,held:1,sold:i===1?1:0,free:i===1?0:1,soldOut:i===1,price:'100.25'
  }));
  const type={id:'t',name:'Suite',active:true,nights:rows};
  const hotel:AvailabilityCalendar={version:2,today,horizonEnd:'2028-08-26',hotelName:'Bay',zone:'Asia/Kolkata',
    types:[type],rooms:[{id:'a',number:'A-101',active:true,typeId:'t'},{id:'b',number:'002',active:false,typeId:'t'}]};
  const entry={id:'block',starts:today,ends:'2028-02-29',reason:'Painting',status:'ONGOING'};

  function setup() {
    const api={availabilityCalendar:vi.fn().mockReturnValue(of(hotel)),maintenanceHistory:vi.fn().mockReturnValue(of([entry])),
      blockRoom:vi.fn().mockReturnValue(of(null)),releaseBlock:vi.fn().mockReturnValue(of(null))};
    const expire=vi.fn();
    const params=new BehaviorSubject(convertToParamMap({id:'one'}));
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:HotelsService,useValue:{}},
      {provide:PricingService,useValue:{}},{provide:InventoryService,useValue:api},{provide:GuestAccess,useValue:{expire}},
      {provide:AuthService,useValue:{csrf:()=>of(null)}}]});
    vi.spyOn(TestBed.inject(ActivatedRoute),'paramMap','get').mockReturnValue(params);
    return {api,expire,params};
  }

  function panel() {
    const fixture=TestBed.createComponent(MaintenancePanel);
    fixture.componentRef.setInput('data',hotel);
    fixture.componentRef.setInput('selection',{type,night:rows[0]});
    fixture.detectChanges();
    return fixture;
  }

  afterEach(()=>vi.restoreAllMocks());

  it('selects a sold-out leap night and keeps it across refresh',async()=>{
    setup();
    const f=TestBed.createComponent(AvailabilityPage);
    await f.whenStable();
    const host=f.nativeElement as HTMLElement;
    const nights=host.querySelectorAll<HTMLButtonElement>('td button');
    expect(nights).toHaveLength(30);
    expect(nights[1].textContent).toContain('Sold out');
    nights[1].click();
    await f.whenStable();
    expect(host.querySelector('dl')?.textContent).toContain('Sellable2');
    expect(host.querySelector('room-maintenance')).toBeNull();
    expect(host.querySelector('nightly-rates')).toBeNull();
    expect(nights[1].getAttribute('aria-pressed')).toBe('true');
    const tab=host.querySelector<HTMLAnchorElement>('a[href*="/maintenance"]');
    expect(tab?.getAttribute('href')).toContain('type=t&night=2028-02-29');
    expect(f.componentInstance.selected()?.night.date).toBe('2028-02-29');
    await f.componentInstance.load();
    expect(f.componentInstance.selected()?.night.date).toBe('2028-02-29');
    expect(followingDate('2028-02-29')).toBe('2028-03-01');
    expect(followingDate('2026-12-31')).toBe('2027-01-01');
  });

  it('discards late hotel responses and handles load and session failures',async()=>{
    const {api,params,expire}=setup();
    const slow=new Subject<AvailabilityCalendar>();
    api.availabilityCalendar.mockReturnValueOnce(slow);
    const f=TestBed.createComponent(AvailabilityPage);
    params.next(convertToParamMap({id:'next'}));
    slow.next({...hotel,hotelName:'Old'});
    await f.whenStable();
    expect(f.componentInstance.calendar()?.hotelName).toBe('Bay');
    api.availabilityCalendar.mockReturnValueOnce(throwError(()=>({status:404})));
    await f.componentInstance.load();
    expect(f.componentInstance.error()).toContain('Unable');
    expect(f.componentInstance.calendar()).toBeNull();
    api.availabilityCalendar.mockReturnValueOnce(throwError(()=>({status:401})));
    await f.componentInstance.load();
    expect(expire).toHaveBeenCalled();
  });

  it('validates dates, trims the reason and reports conflict details without losing input',async()=>{
    const {api}=setup();
    const f=panel();
    await f.whenStable();
    const view=f.componentInstance;
    for (const [start,end] of [['2028-02-27',today],[today,today],[today,'2028-08-27'],['','']]) {
      view.starts=start; view.ends=end;
      await view.block();
      expect(view.error()).toContain('180-night');
    }
    view.starts=today; view.ends=followingDate(today);
    view.reason='  fix  ';
    await view.block();
    expect(view.error()).toContain('5 to 500');
    expect(api.blockRoom).not.toHaveBeenCalled();
    api.blockRoom.mockReturnValueOnce(throwError(()=>({status:409,error:{dates:[today],references:['STAY-42'],detail:'Busy'}})));
    view.reason='  Painting  ';
    await view.block();
    f.detectChanges();
    expect(f.nativeElement.querySelector('[role=alert]').textContent).toContain('STAY-42');
    expect(view.dates).toEqual([today]);
    expect(view.reason.trim()).toBe('Painting');
    const saved=vi.fn();
    view.saved.subscribe(saved);
    await view.block();
    expect(api.blockRoom).toHaveBeenCalledWith('a',{starts:today,ends:'2028-02-29',reason:'Painting',version:2});
    expect(saved).toHaveBeenCalledWith({room:'a',message:'Maintenance scheduled.'});
    expect(view.references).toEqual([]);
  });

  it('protects room selection against slow history and rejects inactive rooms',async()=>{
    const {api,expire}=setup();
    const slow=new Subject<BlockHistory[]>();
    api.maintenanceHistory.mockReturnValueOnce(slow).mockReturnValueOnce(of([]));
    const f=panel();
    const view=f.componentInstance;
    await view.selectRoom('b');
    slow.next([entry]);
    await f.whenStable();
    expect(view.history()).toEqual([]);
    expect(view.active()).toBe(false);
    expect(f.nativeElement.textContent).toContain('history only');
    api.maintenanceHistory.mockReturnValueOnce(throwError(()=>({status:503})));
    await view.selectRoom('a');
    expect(view.failed()).toBe(true);
    api.maintenanceHistory.mockReturnValueOnce(throwError(()=>({status:403})));
    await view.selectRoom('a');
    expect(expire).toHaveBeenCalled();
    await view.selectRoom('');
    expect(view.loading()).toBe(false);
  });

  it('requires release confirmation and suppresses simultaneous submissions',async()=>{
    const {api}=setup();
    const f=panel();
    await f.whenStable();
    const view=f.componentInstance;
    vi.spyOn(window,'confirm').mockReturnValueOnce(false).mockReturnValue(true);
    await view.release(entry);
    expect(api.releaseBlock).not.toHaveBeenCalled();
    const sent=view.release(entry);
    await view.release(entry);
    await sent;
    expect(api.releaseBlock).toHaveBeenCalledExactlyOnceWith('block');
    expect(view.saving()).toBe(false);
  });
});
