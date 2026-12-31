import { AfterViewInit, Component, computed, ElementRef, input, OnChanges, OnDestroy, viewChild } from '@angular/core';
import Chart from 'chart.js/auto';
import { ReportDetails, Performance } from '../../api';

export type View='occupancy'|'revenue'|'prices'|'arrivals'|'cities';
type Series={label:string,values:(string|undefined)[]};

export function chartSeries(view:View,rows:ReportDetails):{labels:string[],series:Series[]} {
  if(view==='cities'){
    const cities=rows.cities!;
    return {labels:cities.map(c=>c.city+', '+c.state),series:[
      {label:'Revenue',values:cities.map(c=>c.amounts?.revenue)},
      {label:'Commission',values:cities.map(c=>c.amounts?.commission)}
    ]};
  }
  if(view==='arrivals'){
    const arrivals=rows.arrivals!;
    return {labels:arrivals.map(a=>a.date!),series:[
      {label:'Cancellations',values:arrivals.map(a=>a.rates?.cancellationRate)},
      {label:'No-shows',values:arrivals.map(a=>a.rates?.noShowRate)}
    ]};
  }
  const dates=new Set<string>();
  const hotels=new Map<string,{name:string,days:Map<string,Performance>}>();
  for(const row of rows.hotelDays!){
    dates.add(row.date!);
    if(!hotels.has(row.hotelId!)) hotels.set(row.hotelId!,{name:row.hotel!,days:new Map()});
    hotels.get(row.hotelId!)!.days.set(row.date!,row.metrics!);
  }
  const labels=[...dates];
  const series:Series[]=[];
  for(const {name,days} of hotels.values()){
    if(view==='occupancy') series.push({label:name,values:labels.map(d=>days.get(d)?.occupancy)});
    else if(view==='revenue') series.push({label:name,values:labels.map(d=>days.get(d)?.occupiedRevenue)});
    else {
      series.push({label:name+' · ADR',values:labels.map(d=>days.get(d)?.adr)});
      series.push({label:name+' · RevPAR',values:labels.map(d=>days.get(d)?.revPar)});
    }
  }
  return {labels,series};
}

// Chart.js consumes integer coordinates. Keep the original strings for tooltips and tables.
// Scale exceptionally large paise amounts before conversion so coordinates remain safe integers.
export function coordinates(series:Series[]){
  let unit=1n;
  const raw=series.map(s=>s.values.map(value=>{
    if(value==null) return null;
    const n=BigInt(value.replace('.',''));
    while(n/unit>1_000_000_000n) unit*=10n;
    return n;
  }));
  return {unit,points:raw.map(row=>row.map(n=>n==null?null:Number(n/unit)))};
}

@Component({
  selector:'report-chart',
  template:`
    <figure>
      <figcaption>{{title()}}</figcaption>
      <div class="plot"><canvas #canvas role="img" [attr.aria-label]="title()+'. See platform reports for detailed values.'"></canvas></div>
      <div class="legend">
        @for(s of data().series;track $index){
          <button type="button" (click)="toggle($index)" [attr.aria-pressed]="visible($index)">
            <span [style.background]="color($index)"></span>{{s.label}}
          </button>
        }
      </div>
    </figure>`,
  styles:[`
    :host { display:block; min-width:0; margin-top:1rem; }
    figure { border:1px solid #d5e2ef; border-radius:.9rem; padding:1rem; }
    figcaption { font-weight:700; margin-bottom:.75rem; }
    .plot { height:16rem; position:relative; }
    .legend { display:flex; flex-wrap:wrap; gap:.35rem; max-height:8rem; overflow:auto; padding:.35rem; }
    button { display:flex; align-items:center; gap:.45rem; font-size:.84rem; padding:.55rem; cursor:pointer; text-align:left; overflow-wrap:anywhere; }
    button[aria-pressed=false] { text-decoration:line-through; color:#59677b; }
    span { flex:none; width:.9rem; height:.9rem; border-radius:.25rem; }
    button:focus-visible { outline:3px solid #036ee4; }
  `]
})
export class ReportChart implements AfterViewInit,OnChanges,OnDestroy {
  readonly view=input.required<View>();
  readonly title=input.required<string>();
  readonly rows=input.required<ReportDetails>();
  private canvas=viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?:Chart;
  readonly data=computed(()=>chartSeries(this.view(),this.rows()));
  color(index:number){return ['#0059be','#007863','#a44514','#7545ad','#922c61','#475673'][index%6];}
  visible(i:number){return this.chart?.isDatasetVisible(i)??true;}
  toggle(i:number){
    this.chart?.setDatasetVisibility(i,!this.visible(i));
    this.chart?.update();
  }
  ngAfterViewInit(){this.draw();}
  ngOnChanges(){
    if(this.chart){
      this.chart.destroy();
      this.draw();
    }
  }
  private draw(){
    const view=this.view();
    const {labels,series}=this.data();
    const {points,unit}=coordinates(series);
    const cash=view==='revenue'||view==='prices'||view==='cities';
    const format=(s:string)=>cash?'₹'+s:s+'%';
    this.chart=new Chart(this.canvas().nativeElement,{
      type:view==='cities'?'bar':'line',
      data:{labels,datasets:series.map((s,i)=>({
        label:s.label,data:points[i],borderColor:this.color(i),backgroundColor:this.color(i),
        borderWidth:2,pointRadius:3,borderDash:i%2?[6,3]:[],spanGaps:false
      }))},
      options:{
        animation:false,maintainAspectRatio:false,responsive:true,
        interaction:{mode:'index',intersect:false},
        plugins:{legend:{display:false},tooltip:{callbacks:{
          label:ctx=>ctx.dataset.label+' · '+format(series[ctx.datasetIndex].values[ctx.dataIndex]!)
        }}},
        scales:{
          x:{ticks:{maxTicksLimit:8}},
          y:{beginAtZero:true,suggestedMax:cash?undefined:10000,ticks:{precision:0,callback:value=>{
            if(!Number.isInteger(value)) return '';
            const n=BigInt(value)*unit;
            return format(String(n/100n)+(n%100n?'.'+String(n%100n).padStart(2,'0'):''));
          }}}
        }
      }
    });
  }
  ngOnDestroy(){this.chart?.destroy();}
}
