import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ReportsService, ReportSummary } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import Reports from './reports';
import { chartSeries, coordinates } from './report-chart';

const charts=vi.hoisted(()=>({draw:vi.fn(),destroy:vi.fn(),update:vi.fn()}));
vi.mock('chart.js/auto',()=>({default:class {
  private hidden=new Set<number>();
  constructor(_:unknown,config:unknown){charts.draw(config);}
  isDatasetVisible(i:number){return !this.hidden.has(i);}
  setDatasetVisibility(i:number,value:boolean){if(value)this.hidden.delete(i);else this.hidden.add(i);}
  update(){charts.update();}
  destroy(){charts.destroy();}
}}));

describe('Platform reports',()=>{
  const metrics={active:100,blocked:10,available:90,occupied:72,occupiedRevenue:'180000.00',
    occupancy:'80.00',adr:'2500.00',revPar:'2000.00'};
  const rates={confirmed:100,cancelled:20,eligible:80,missed:8,cancellationRate:'20.00',noShowRate:'10.00'};
  const amounts={gross:'190000.00',discount:'10000.00',occupiedRevenue:'180000.00',retained:'0.00',
    revenue:'180000.00',gst:'21600.00',refunds:'0.00',refunded:'0.00',commission:'27000.00',
    payout:'153000.00',receivable:'0.00'};
  const date='2028-02-29';
  const data:ReportSummary={asOf:'2028-03-01T02:00:00Z',metrics,rates,amounts,
    hotels:[{id:'bay',cityId:'c',city:'Panaji',name:'Bay',state:'Goa'}],
    details:{hotelDays:[{date,hotelId:'bay',hotel:'Bay',city:'Panaji',metrics}],
      arrivals:[{date,rates}],cities:[{cityId:'c',city:'Panaji',state:'Goa',amounts}]}};
  async function setup(first=of(data)){
    vi.clearAllMocks();
    const reportSummary=vi.fn().mockReturnValueOnce(first).mockReturnValue(of(data));
    const expire=vi.fn();
    TestBed.configureTestingModule({providers:[{provide:ReportsService,useValue:{reportSummary}},
      {provide:GuestAccess,useValue:{expire}}]});
    const f=TestBed.createComponent(Reports);
    f.detectChanges();
    await f.whenStable();
    f.detectChanges();
    return {f,c:f.componentInstance,reportSummary,expire};
  }

  it('uses one inclusive filter selection and one exact snapshot for cards, tables and charts',async()=>{
    const {f,c,reportSummary}=await setup();
    c.start=date;
    c.through=date;
    c.city='c';
    c.hotel='bay';
    await c.load();
    f.detectChanges();
    expect(reportSummary).toHaveBeenLastCalledWith(date,'2028-03-01','c','bay',true);
    expect(c.period()).toContain('Bay');
    expect(f.nativeElement.querySelectorAll('canvas')).toHaveLength(5);
    expect(f.nativeElement.querySelectorAll('table')).toHaveLength(3);
    expect(f.nativeElement.querySelector('dl').textContent).toContain('80.00%');
    expect(f.nativeElement.textContent).toContain('₹1,80,000.00');
    expect(f.nativeElement.textContent).toContain('10.00%');
    expect(c.money('9007199254740993.01')).toBe('₹9,00,71,99,25,47,40,993.01');
    const toggle=f.nativeElement.querySelector('report-chart button');
    toggle.click();
    f.detectChanges();
    expect(toggle.getAttribute('aria-pressed')).toBe('false');
    expect(charts.update).toHaveBeenCalled();
    const city=charts.draw.mock.calls.at(-1)![0];
    expect(city.options.plugins.tooltip.callbacks.label({dataset:{label:'Revenue'},datasetIndex:0,dataIndex:0}))
      .toBe('Revenue · ₹180000.00');
    expect(city.options.scales.y.ticks.callback(1234)).toBe('₹12.34');
    f.destroy();
    expect(charts.destroy).toHaveBeenCalled();
  });

  it('distinguishes zero from N/A and replaces stale data with empty or failed results',async()=>{
    const {c,reportSummary,f,expire}=await setup();
    expect(c.money('0.00')).toBe('₹0.00');
    expect(c.money()).toBe('N/A');
    expect(c.percent()).toBe('N/A');
    c.start='2028-03-01';c.through=date;
    await c.load();
    expect(c.result()).toBeNull();
    expect(reportSummary).toHaveBeenCalledTimes(1);
    c.through=c.start;
    reportSummary.mockReturnValueOnce(of({...data,details:{cities:[],hotelDays:[],arrivals:[]}}))
      .mockReturnValueOnce(of({})).mockReturnValueOnce(throwError(()=>({status:400})))
      .mockReturnValueOnce(throwError(()=>({status:403})));
    await c.load();f.detectChanges();
    expect(f.nativeElement.textContent).toContain('No confirmed arrivals');
    expect(f.nativeElement.querySelectorAll('canvas')).toHaveLength(0);
    await c.load();
    expect(c.error()).toContain('Could not load');
    await c.load();
    expect(c.error()).toContain('Check the dates');
    await c.load();
    expect(expire).toHaveBeenCalled();
    await c.load();
    expect(c.error()).toBe('');
  });

  it('prevents overlapping refreshes',async()=>{
    const waiting=new Subject<ReportSummary>();
    const {c,reportSummary}=await setup(waiting.asObservable());
    await c.load();
    expect(reportSummary).toHaveBeenCalledTimes(1);
    waiting.next(data);
    await Promise.resolve();
    expect(c.busy()).toBe(false);
  });

  it('keeps hotel gaps and null metrics out of plotted zeroes and handles large amounts',()=>{
    const rows={hotelDays:[...data.details!.hotelDays!,{hotelId:'other',hotel:'Other',date:'2028-03-01',metrics:{}}]};
    const prices=chartSeries('prices',rows);
    expect(prices.labels).toEqual([date,'2028-03-01']);
    expect(prices.series[0].values).toEqual(['2500.00',undefined]);
    expect(coordinates(prices.series).points[1]).toEqual([200000,null]);
    const large=coordinates([{label:'Revenue',values:['10000000000000000.01','0.00']}]);
    expect(large.unit).toBeGreaterThan(1n);
    expect(large.points[0][1]).toBe(0);
  });
});
