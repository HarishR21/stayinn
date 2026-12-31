import { Component, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { DeskPage, DeskPayment, DeskStay, FrontDeskService, RoomChoice } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Occupancy } from './occupancy';
import { Departure } from './departure';

const queues = [
  ['ARRIVALS','Arrivals'], ['DEPARTURES','Departures'], ['CURRENT','Current stays'],
  ['OVERDUE','Overdue'], ['BALANCES','Pending payments'], ['NO_SHOWS','No-shows'],
] as const;
type Queue = typeof queues[number][0];

@Component({
  imports:[FormsModule,MatButton,Departure,Occupancy],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css','../hotel/workspace-controls.css','./desk.css'],
  templateUrl:'./desk.html',
})
export default class Desk {
  private api=inject(FrontDeskService);
  private access=inject(GuestAccess);
  private revision=0;
  readonly queues=queues;
  readonly data=signal<DeskPage|null>(null);
  readonly error=signal('');
  readonly message=signal('');
  readonly busy=signal(false);
  readonly choices=signal<RoomChoice[]>([]);
  readonly problem=signal('');
  readonly active=signal<DeskStay|null>(null);
  hotel='';
  queue:Queue='ARRIVALS';
  page=0;
  search='';
  applied='';
  tender:DeskPayment.MethodEnum='CASH';
  reference='';
  received=false;

  readonly occupancy=viewChild(Occupancy);
  board=signal(false);
  names:Record<string,string>={};
  people(r:RoomChoice){
    return (this.names[r.commitmentId!]??'').split(/\r?\n/).map(n=>n.trim()).filter(Boolean);
  }
  invalidNames(){ return this.choices().some(r=>this.invalid(r)); }
  invalid(r:RoomChoice){
    const names=this.people(r);
    return names.length>(r.adults??0)+(r.children??0) || names.some(n=>n.length>100 || /[\u0000-\u001f\u007f]/.test(n));
  }
  viewBooking(reference:string){
    this.board.set(false);
    this.search=reference;
    void this.load('CURRENT',0,reference);
  }

  constructor() {
    const route=inject(ActivatedRoute);
    route.paramMap.pipe(takeUntilDestroyed()).subscribe(params=>{
      this.board.set(false);
      this.names={};
      this.hotel=params.get('id')!;
      this.search=this.applied='';
      this.data.set(null);
      this.message.set('');
      this.active.set(null);
      this.choices.set([]);
      const requested=route.snapshot?.queryParamMap?.get('queue');
      void this.load(queues.find(([key])=>key===requested)?.[0]??'ARRIVALS',0);
    });
  }

  local(page:DeskPage) {
    return new Intl.DateTimeFormat('en-IN',{dateStyle:'medium',timeStyle:'short',
      timeZone:page.hotel!.zone}).format(new Date(page.now!));
  }

  async load(queue=this.queue,page=0,search=this.applied):Promise<void> {
    const token=++this.revision;
    this.queue=queue;
    this.page=page;
    this.applied=search.trim();
    this.busy.set(true);
    this.error.set('');
    try {
      const result=await firstValueFrom(this.api.frontDesk(this.hotel,queue,this.applied,page));
      if(token!==this.revision) return;
      if(page && !result.items?.length) return this.load(queue,page-1);
      this.data.set(result);
    } catch(e:any) {
      if(token!==this.revision) return;
      if(e.status===401 || e.status===403) this.access.expire();
      this.error.set('Unable to load this hotel. Check your access or try again.');
    } finally { if(token===this.revision) this.busy.set(false); }
  }

  open(stay:DeskStay,dialog:HTMLDialogElement) {
    this.names={};
    this.active.set(stay);
    this.problem.set('');
    this.message.set('');
    this.choices.set([]);
    this.received=false;
    this.reference='';
    this.tender='CASH';
    dialog.showModal();
    if(stay.eligible) void this.options(stay);
  }

  async options(stay:DeskStay,index=0,room?:string) {
    const prefix=this.choices().slice(0,index).map(r=>r.suggested!);
    if(room) prefix.push(room);
    const token=++this.revision;
    this.received=false;
    this.busy.set(true);
    this.problem.set('');
    try {
      const rows=await firstValueFrom(this.api.roomOptions(stay.bookingId!,this.hotel,prefix));
      if(token===this.revision) this.choices.set(rows);
    } catch {
      if(token===this.revision) {
        this.choices.set([]);
        this.problem.set('No safe assignment available. Close and refresh to check availability and arrival time.');
      }
    } finally { if(token===this.revision) this.busy.set(false); }
  }

  async confirm(stay:DeskStay,dialog:HTMLDialogElement) {
    if(this.busy() || this.invalidNames() || this.problem() || (stay.eligible && !this.choices().length)
      || (stay.due!=='0.00' && !this.received)) return;
    const token=++this.revision;
    this.busy.set(true);
    const payment=stay.due==='0.00'?undefined:{
      amount:stay.due!, method:this.tender, reference:this.reference.trim() || undefined,
    };
    try {
      const result=await firstValueFrom(stay.eligible?
        this.api.checkIn(stay.bookingId!,this.hotel,{version:stay.version!,payment,
          assignments:this.choices().map(r=>({commitmentId:r.commitmentId!,roomId:r.suggested!,occupants:this.people(r)}))}):
        this.api.deskPayment(stay.bookingId!,this.hotel,stay.version!,payment!));
      if(token!==this.revision) return;
      this.message.set(stay.reference+(stay.eligible?' checked in.':' payment recorded.')+
        (result.receiptId?' Receipt '+result.receiptId:''));
    } catch {
      if(token!==this.revision) return;
      this.message.set('Could not confirm the result. Check current stays and pending payments before collecting again.');
    }
    this.active.set(null);
    dialog.close();
    await this.load(this.queue,this.page);
  }
}
