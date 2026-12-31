import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AdministrationService, HotelsService, ReportsService, PartnersService } from '../api';
import { GuestAccess } from '../core/guest-access';
import { signal } from '@angular/core';
import { Approvals } from './approvals';
import { InboxStore } from './notifications/inbox-store';
import AdminDashboard from './admin-dashboard';

describe('Admin dashboard',()=>{
  it('shows only authorized approval counts and keeps other queues available on failure',async()=>{
    const session=signal({role:'PARTNER',status:'ACTIVE'});
    const partnerQueue=vi.fn(()=>of({totalElements:8}));
    TestBed.configureTestingModule({providers:[provideRouter([]),Approvals,
      {provide:GuestAccess,useValue:{session}},
      {provide:PartnersService,useValue:{partnerQueue}},
      {provide:HotelsService,useValue:{listHotels:()=>throwError(()=>({status:503}))}}]});
    const approvals=TestBed.inject(Approvals);
    TestBed.tick();
    expect(partnerQueue).not.toHaveBeenCalled();
    session.set({role:'ADMIN',status:'ACTIVE'});
    TestBed.tick();
    expect(approvals.data()?.applications?.totalElements).toBe(8);
    expect(approvals.data()?.hotels).toBeNull();
    approvals.reload();
    TestBed.tick();
    expect(partnerQueue).toHaveBeenCalledTimes(2);
    session.set({role:'GUEST',status:'ACTIVE'});
    TestBed.tick();
    expect(approvals.data()).toBeNull();
  });

  it('loads active counts independently and retries unavailable figures',async()=>{
    const listAccounts=vi.fn(()=>of({totalElements:15}));
    const reportSummary=vi.fn().mockReturnValueOnce(throwError(()=>({status:503})))
      .mockReturnValue(of({metrics:{occupancy:'43.00'},amounts:{revenue:'12345.00'}}));
    const reload=vi.fn();
    TestBed.configureTestingModule({providers:[provideRouter([]),
      {provide:Approvals,useValue:{data:()=>({applications:{items:[]},hotels:{items:[]}}),reload}},
      {provide:InboxStore,useValue:{latest:()=>({items:[]}),count:()=>0,error:()=>'',load:vi.fn()}},
      {provide:AdministrationService,useValue:{listAccounts}},
      {provide:HotelsService,useValue:{listHotels:()=>of({totalElements:4})}},
      {provide:ReportsService,useValue:{reportSummary}}]});
    const f=TestBed.createComponent(AdminDashboard);
    await f.whenStable();
    expect(listAccounts).toHaveBeenCalledWith('','PARTNER','ACTIVE',0,10);
    expect(f.nativeElement.textContent).toContain('Some figures are unavailable');
    await f.componentInstance.load();
    f.detectChanges();
    expect(reload).toHaveBeenCalled();
    expect(f.nativeElement.textContent).toContain('43.00%');
    expect(f.nativeElement.textContent).toContain('₹12,345.00');
  });
});
