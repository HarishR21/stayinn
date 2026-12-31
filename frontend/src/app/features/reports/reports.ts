import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { ReportHotel, ReportsService, ReportSummary } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { ReportChart } from './report-chart';

const day=86400000;
const iso=(ms:number)=>new Date(ms).toISOString().slice(0,10);

@Component({
  imports:[FormsModule,MatButton,DatePipe,ReportChart],
  templateUrl:'./reports.html',
  styleUrl:'./reports.css'
})
export default class Reports {
  private api=inject(ReportsService);
  private access=inject(GuestAccess);
  private today=Date.now()+330*60000;
  start=iso(this.today-29*day);
  through=iso(this.today);
  city='';
  hotel='';
  readonly result=signal<ReportSummary|null>(null);
  readonly hotels=signal<ReportHotel[]>([]);
  readonly cities=computed(()=>Array.from(new Map(this.hotels().map(h=>[h.cityId,h])).values()));
  readonly busy=signal(false);
  readonly error=signal('');
  readonly period=signal('');

  constructor(){ void this.load(); }

  money(value?:string){
    if(value==null) return 'N/A';
    const [whole,cents]=value.split('.');
    return '₹'+BigInt(whole).toLocaleString('en-IN')+'.'+cents;
  }
  percent(value?:string){ return value==null?'N/A':value+'%'; }

  range(days:number){
    const today=Date.now()+330*60000;
    this.start=iso(today-(days-1)*day);
    this.through=iso(today);
    void this.load();
  }

  async load(){
    if(this.busy()) return;
    this.error.set('');
    this.result.set(null);
    if(!this.start || !this.through || this.start>this.through || this.through>='9999-12-31'){
      this.error.set('Select a valid date range. The last date must be on or after the first.');
      return;
    }
    this.busy.set(true);
    try {
      const data=await firstValueFrom(this.api.reportSummary(this.start,iso(Date.parse(this.through)+day),
        this.city||undefined,this.hotel||undefined,true));
      if(!data.metrics || !data.amounts || !data.rates || !data.hotels || !data.details?.hotelDays ||
        !data.details.arrivals || !data.details.cities) throw new Error('Incomplete dashboard');
      this.hotels.set(data.hotels);
      const place=this.hotel?data.hotels.find(h=>h.id===this.hotel)?.name:
        this.city?data.hotels.find(h=>h.cityId===this.city)?.city:'All hotels';
      this.period.set(place+' · '+this.start+' to '+this.through);
      this.result.set(data);
    } catch(e:any){
      if(e.status===401 || e.status===403) this.access.expire();
      this.error.set(e.status===400?'Check the dates and hotel selection.':'Could not load reports. Please try again.');
    } finally { this.busy.set(false); }
  }
}
