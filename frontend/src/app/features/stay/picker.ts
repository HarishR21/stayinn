import { Rupees, PartySize } from '../guest-display';
import { Component, inject, input, output, signal, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ParamMap } from '@angular/router';
import { EMPTY, Subject, catchError, switchMap } from 'rxjs';
import { HotelPage, RoomChoices, RoomOption, QuoteRequest } from '../../api';
import { defaults, dayAfter, Party } from '../search/discovery';
import { Gallery } from './gallery';
import { Breakdown } from './breakdown';
import { StayService } from './stay-service';

export interface Selection {
  checkIn:string;
  checkOut:string;
  rooms:Party[];
  choices:string[];
  amenities:string[];
}

export function fromSearch(params:ParamMap):Selection {
  const dates=defaults();
  const rooms=params.getAll('room').slice(0,4).map(pair=>{
    const [adults,children]=pair.split(',').map(Number);
    return {adults,children};
  });
  if(!rooms.length) rooms.push({adults:2,children:0});
  return {checkIn:params.get('checkIn')??dates.checkIn,checkOut:params.get('checkOut')??dates.checkOut,
    rooms,choices:rooms.map(()=>''),amenities:params.getAll('amenityIds')};
}

@Component({
  selector:'stay-picker',
  imports:[Rupees,PartySize,FormsModule,Gallery,Breakdown],
  styleUrls:['../search/search.css','stay.css'],
  styles:`.choice{align-items:start;border-radius:1.1rem}
    .choice .badge{margin-bottom:.5rem}
    .choice .rate strong{font-size:1.25rem;display:block}
    .choice dl{background:var(--wash);padding:.8rem;border-radius:.75rem}
    .choice dl div{flex:auto}
    .choice .amenities li{font-size:.85rem;padding:.3rem .55rem}
    .choice button{width:100%}`,
  templateUrl:'picker.html'
})
export class Picker implements OnInit {
  private api=inject(StayService);
  hotel=input.required<HotelPage>();
  initial=input.required<Selection>();
  selection=output<QuoteRequest|null>();
  private refresh=new Subject<void>();
  dates=defaults();
  dayAfter=dayAfter;
  stay!:Selection;
  options=signal<RoomChoices[]>([]);
  error=signal('');
  loading=signal(false);
  notice=signal('');

  constructor(){
    this.refresh.pipe(switchMap(()=>{
      this.selection.emit(null);
      this.options.set([]);
      this.error.set('');
      this.notice.set('');
      const {checkIn,checkOut,rooms,amenities,choices}=this.stay;
      this.loading.set(false);
      if(!checkIn||!checkOut||checkIn<this.dates.checkIn||checkOut<=checkIn||
          checkOut>this.dates.last||checkOut>dayAfter(checkIn,30)){
        this.error.set('Select 1–30 nights, with checkout within 180 days.');
        return EMPTY;
      }
      if(rooms.length<1||rooms.length>4||!rooms.some(r=>r.adults>0)||
        rooms.some(r=>[r.adults,r.children].some(n=>!Number.isInteger(n)||n<0)||r.adults+r.children===0)){
        this.error.set('Use whole counts, at least one guest per room and one adult overall.');
        return EMPTY;
      }
      this.loading.set(true);
      return this.api.available(this.hotel().profile!.id!,checkIn,checkOut,rooms.map(r=>r.adults+','+r.children),
        amenities,choices).pipe(catchError(e=>{
          this.loading.set(false);
          this.error.set(e.status===404?'This hotel is no longer available.':e.status===400?
            'Check the dates and guest counts for this hotel.':'Availability could not be checked. Please retry.');
          return EMPTY;
        }));
    }),takeUntilDestroyed()).subscribe(data=>this.receive(data));
  }

  ngOnInit(){
    this.stay=structuredClone(this.initial());
    this.check();
  }

  check(){ this.refresh.next(); }

  receive(data:RoomChoices[]){
    this.loading.set(false);
    if(data.length!==this.stay.rooms.length||data.some((r,i)=>r.room!==i+1||!r.options?.length)){
      this.stay.choices=this.stay.rooms.map(()=>'');
      this.error.set('Sold out for these dates or group size. Try different dates or adjust the guests in each room.');
      return;
    }
    const retained=data.map((row,i)=>row.selected && row.selected===this.stay.choices[i] &&
      row.options?.some(o=>o.roomTypeId===row.selected)?row.selected:'');
    if(this.stay.choices.some((v,i)=>v && retained[i]!==v))
      this.notice.set('An earlier choice is no longer available. Please choose again.');
    this.stay.choices=retained;
    this.options.set(data);
    if(retained.every(Boolean)){
      this.selection.emit({checkIn:this.stay.checkIn,checkOut:this.stay.checkOut,amenityIds:this.stay.amenities,
        rooms:this.stay.rooms.map((r,i)=>({...r,roomTypeId:retained[i]}))});
    }
  }

  choose(i:number,id:string){
    this.stay.choices[i]=this.stay.choices[i]===id?'':id;
    this.check();
  }

  add(){
    this.stay.rooms.push({adults:1,children:0});
    this.stay.choices.push('');
    this.check();
  }

  remove(i:number){
    this.stay.rooms.splice(i,1);
    this.stay.choices.splice(i,1);
    this.check();
  }

  type(option:RoomOption){ return this.hotel().types?.find(t=>t.id===option.roomTypeId); }
  photos(option:RoomOption){ return this.hotel().gallery?.filter(g=>g.typeId===option.roomTypeId)??[]; }
}
