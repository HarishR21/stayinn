import { Component, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { FrontDeskService, OccupancyRoom } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  selector:'room-occupancy',
  imports:[FormsModule],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./occupancy.css'],
  templateUrl:'./occupancy.html'
})
export class Occupancy {
  private api=inject(FrontDeskService);
  private access=inject(GuestAccess);
  readonly hotel=input.required<string>();
  readonly booking=output<string>();
  readonly labels:Record<string,string>={
    OCCUPIED:'Occupied',VACANT:'Vacant',DEPARTING:'Checkout today',OVERDUE:'Overdue',MAINTENANCE:'Maintenance',INACTIVE:'Inactive'
  };
  readonly statuses=Object.keys(this.labels);
  readonly rooms=signal<OccupancyRoom[]>([]);
  readonly types=computed(()=>[...new Set(this.rooms().map(r=>r.typeName))]);
  readonly occupied=computed(()=>this.rooms().filter(r=>r.bookingId).length);
  readonly selected=signal<OccupancyRoom|null>(null);
  readonly busy=signal(false);
  readonly error=signal(false);
  readonly term=signal('');
  readonly type=signal('');
  readonly status=signal('');
  list=false;
  readonly filtered=computed(()=>{
    const q=this.term().trim().toLowerCase();
    return this.rooms().filter(r=>(!this.type() || this.type()===r.typeName) &&
      (!this.status() || this.status()===r.status) &&
      [r.number,r.contact,r.occupants,r.reference].join(' ').toLowerCase().includes(q));
  });

  ngOnInit(){ void this.load(); }
  async load(){
    this.busy.set(true);
    this.error.set(false);
    this.selected.set(null);
    this.rooms.set([]);
    try { this.rooms.set(await firstValueFrom(this.api.roomOccupancy(this.hotel()))); }
    catch(e:any){
      if(e.status===401 || e.status===403) this.access.expire();
      this.error.set(true);
    } finally { this.busy.set(false); }
  }
}
