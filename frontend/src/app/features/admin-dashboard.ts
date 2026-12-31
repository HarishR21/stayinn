import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of, firstValueFrom } from 'rxjs';
import { AdministrationService, HotelsService, ReportsService, ReportSummary } from '../api';
import { Approvals } from './approvals';
import { InboxStore } from './notifications/inbox-store';
import { Rupees, StayDate } from './guest-display';
import { ReportChart } from './reports/report-chart';

@Component({
  imports:[RouterLink,DatePipe,Rupees,StayDate,ReportChart],
  templateUrl:'./admin-dashboard.html',
  styleUrl:'./admin-dashboard.css'
})
export default class AdminDashboard {
  readonly approvals=inject(Approvals);
  readonly inbox=inject(InboxStore);
  private users=inject(AdministrationService);
  private hotels=inject(HotelsService);
  private reports=inject(ReportsService);
  readonly busy=signal(false);
  readonly report=signal<ReportSummary|null>(null);
  readonly partners=signal<number|undefined>(undefined);
  readonly properties=signal<number|undefined>(undefined);
  readonly updated=signal<Date|null>(null);
  readonly date=(offset:number)=>new Date(Date.now()+330*60000+offset*86400000).toISOString().slice(0,10);
  start=this.date(-29);
  through=this.date(0);
  constructor(){ void this.load(); }
  async load(){
    if(this.busy()) return;
    this.busy.set(true);
    if(this.updated()){this.approvals.reload();this.inbox.load();}
    this.start=this.date(-29);
    this.through=this.date(0);
    const result=await firstValueFrom(forkJoin({
      report:this.reports.reportSummary(this.start,this.date(1),undefined,undefined,true).pipe(catchError(()=>of(null))),
      partners:this.users.listAccounts('','PARTNER','ACTIVE',0,10).pipe(catchError(()=>of(null))),
      hotels:this.hotels.listHotels('','APPROVED',0,10).pipe(catchError(()=>of(null)))
    }));
    this.report.set(result.report);
    this.partners.set(result.partners?.totalElements);
    this.properties.set(result.hotels?.totalElements);
    this.updated.set(new Date());
    this.busy.set(false);
  }
}
