import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject, firstValueFrom, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, DeskPage, FrontDeskService, HotelsService, InventoryService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { InboxStore } from '../notifications/inbox-store';
import { Switcher } from '../hotel/switcher';
import Dashboard, { portfolio } from './dashboard';
import Overview, { inventoryToday } from './overview';
import { landing, operational, partnerLanding, property, Workspace } from './workspace';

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

  it('renders loading, retry, onboarding and portfolio links with recent account activity',()=>{
    const pending=new Subject();
    const listHotels=vi.fn().mockReturnValueOnce(pending).mockReturnValueOnce(of({items:[],totalElements:0}))
      .mockReturnValue(of({items:[{...hotel,name:'Bay House'}],totalElements:1}));
    const inbox={error:()=>'',count:()=>1,latest:()=>({items:[{id:'one',subject:'Listing approved'}]})};
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:HotelsService,useValue:{listHotels}},
      {provide:AuthService,useValue:{myProfile:()=>of({fullName:'Owner'})}},{provide:InboxStore,useValue:inbox}]});
    const fixture=TestBed.createComponent(Dashboard);
    const root:HTMLElement=fixture.nativeElement;
    fixture.detectChanges();
    expect(root.textContent).toContain('Loading hotels');
    pending.error(new Error());
    fixture.detectChanges();
    root.querySelector('button')!.click();
    fixture.detectChanges();
    expect(root.textContent).toContain('No hotels yet');
    fixture.componentInstance.refresh.next();
    fixture.detectChanges();
    expect(root.textContent).toContain('Welcome, Owner');
    expect(root.textContent).toContain('Listing approved');
    expect(root.querySelector('a[href="/partner/hotels/a/overview"]')?.textContent).toContain('Bay House');
    expect(root.querySelectorAll('nav a')).toHaveLength(5);
  });

  it('resolves owned hotel routes, restricts pending hotels and recovers from missing properties',async()=>{
    const api={listHotels:()=>of({totalElements:1,items:[hotel]}),
      hotelDetail:(id:string)=>id==='missing'?throwError(()=>new Error()):of({hotel:id==='a'?hotel:{id,status:'PENDING_APPROVAL'}})};
    TestBed.configureTestingModule({providers:[provideRouter([
      {path:'partner/dashboard',component:Dashboard,canActivate:[partnerLanding]},
      {path:'partner/hotels/:id/overview',component:Overview,resolve:{property}},
      {path:'partner/hotels/:id',component:Dashboard,resolve:{property}},
      {path:'partner/hotels',component:Dashboard}
    ]),{provide:HotelsService,useValue:api},{provide:GuestAccess,useValue:{session:()=>({role:'PARTNER',status:'ACTIVE'})}}]});
    const router=TestBed.inject(Router),workspace=TestBed.inject(Workspace);
    await router.navigateByUrl('/partner/dashboard?start=1');
    expect(workspace.id()).toBe('a');
    expect(workspace.section()).toBe('overview');
    expect(workspace.links().map(link=>link[1])).toContain('Front desk');
    const picker=TestBed.createComponent(Switcher);
    picker.componentRef.setInput('section','maintenance');
    expect(picker.componentInstance.destination(hotel)).toEqual(['/partner/hotels','a','maintenance']);
    expect(picker.componentInstance.destination({id:'b',status:'REJECTED'})).toEqual(['/partner/hotels','b']);
    await router.navigateByUrl('/partner/hotels/b/overview');
    expect(router.url).toBe('/partner/hotels/b');
    expect(workspace.links().map(link=>link[1])).toEqual(['Hotel details','Notifications','All hotels']);
    expect(workspace.inbox()).toBe('/partner/hotels/b/notifications');
    await router.navigateByUrl('/partner/hotels/missing');
    expect(router.url).toBe('/partner/hotels?unavailable=1');
    expect(workspace.id()).toBeUndefined();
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
    const fixture=TestBed.createComponent(Overview);
    const view=fixture.componentInstance;
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Loading hotel activity');
    expect(slow.observed).toBe(true);
    params.next(convertToParamMap({id:'b'}));
    expect(slow.observed).toBe(false);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Rooms tonight');
    expect(view.view()).toMatchObject({base:'/partner/hotels/b'});
    calendar.mockReturnValueOnce(throwError(()=>new Error()));
    view.refresh.next();
    expect(view.view()).toEqual({error:true});
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Unable to load');
    view.refresh.next();
    expect(view.view()?.error).toBe(false);
  });
});
