import { Component, inject, input, output, signal, OnChanges } from '@angular/core';
import { DatePipe, TitleCasePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom, Observable } from 'rxjs';
import { AuthService, AvailabilityCalendar, BlockHistory, InventoryService, ManagedRoom } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Selection } from './calendar';

export function followingDate(date:string) {
  const start=new Date(date+'T00:00:00Z');
  start.setUTCDate(start.getUTCDate()+1);
  return start.toISOString().slice(0,10);
}

@Component({
  selector:'room-maintenance',
  imports:[FormsModule,MatButton,DatePipe,TitleCasePipe],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  template:`
    <h2>Maintenance</h2>
    @if (rooms.length) {
      <fieldset class="panel" [disabled]="saving()">
        <label>Physical room
          <select [ngModel]="roomId" (ngModelChange)="selectRoom($event)">
            @for (room of rooms; track room.id) {
              <option [value]="room.id">{{room.number}}{{room.active?'':' (inactive)'}}</option>
            }
          </select>
        </label>
        @if (active()) {
          <div class="fields">
            <label>First blocked night<input type="date" [min]="data().today" [max]="data().horizonEnd" [(ngModel)]="starts"/></label>
            <label>Available again<input type="date" [min]="data().today" [max]="data().horizonEnd" [(ngModel)]="ends"/></label>
          </div>
          <small>The end date is excluded. Choose nights before {{data().horizonEnd | date:'d MMM y'}} in {{data().zone}}.</small>
          <label>Maintenance reason<textarea rows="2" minlength="5" maxlength="500" [(ngModel)]="reason"></textarea></label>
          <div class="actions mt-4">
            <button matButton="filled" [disabled]="loading()" (click)="block()">Block room</button>
          </div>
        } @else { <p>Inactive rooms are available for history only.</p> }
      </fieldset>
      @if (error()) {
        <div class="error" role="alert">
          <p>{{error()}}</p>
          @if (dates.length) { <p>Affected nights · {{dates.join(', ')}}</p> }
          @if (references.length) { <p>Booking references · {{references.join(', ')}}</p> }
        </div>
      }
      @if (saving()) { <p role="status">Saving maintenance…</p> }
      <h3>Maintenance history</h3>
      @if (loading()) { <p role="status">Loading history…</p> }
      @else if (failed()) { <button class="link" (click)="selectRoom(roomId)">Retry history</button> }
      @else {
        @for (entry of history(); track entry.id) {
          <article class="panel">
            <div class="actions">
              <strong>{{entry.starts | date:'d MMM y'}} – {{entry.ends | date:'d MMM y'}} (end excluded)</strong>
              <span class="badge">{{entry.status | titlecase}}</span>
              @if (entry.status==='SCHEDULED' || entry.status==='ONGOING') {
                <button class="link" [disabled]="saving()" (click)="release(entry)">Release block</button>
              }
            </div>
            <p>{{entry.reason}}</p>
            @if (entry.releaseFrom) { <p>Released from {{entry.releaseFrom | date:'d MMM y'}}</p> }
          </article>
        } @empty { <p>No maintenance recorded for this room.</p> }
      }
    } @else { <p>This type has no physical rooms.</p> }`
})
export class MaintenancePanel implements OnChanges {
  readonly data=input.required<AvailabilityCalendar>();
  readonly selection=input.required<Selection>();
  readonly preferred=input('');
  readonly saved=output<{room:string;message:string}>();
  readonly writing=output<boolean>();
  private api=inject(InventoryService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  rooms:ManagedRoom[]=[];
  roomId='';
  starts='';
  ends='';
  reason='';
  dates:string[]=[];
  references:string[]=[];
  readonly error=signal('');
  readonly history=signal<BlockHistory[]>([]);
  readonly loading=signal(false);
  readonly failed=signal(false);
  readonly saving=signal(false);
  private sequence=0;

  ngOnChanges(changes?:import('@angular/core').SimpleChanges) {
    if(changes?.['preferred']) this.roomId=this.preferred();
    const {type,night}=this.selection();
    this.starts=night.date!;
    this.ends=followingDate(this.starts);
    this.rooms=this.data().rooms?.filter(r=>r.typeId===type.id)??[];
    const id=this.rooms.find(r=>r.id===(this.roomId||this.preferred()))?.id
      ??this.rooms.find(r=>r.active)?.id??this.rooms[0]?.id;
    void this.selectRoom(id??'');
  }

  active() { return this.rooms.find(r=>r.id===this.roomId)?.active; }

  private clear() {
    this.dates=[];
    this.references=[];
    this.error.set('');
  }

  async selectRoom(id:string) {
    const seq=++this.sequence;
    this.roomId=id;
    this.reason='';
    this.clear();
    this.history.set([]);
    this.loading.set(!!id);
    this.failed.set(false);
    if (!id) return;
    try {
      const rows=await firstValueFrom(this.api.maintenanceHistory(id));
      if (seq===this.sequence) this.history.set(rows);
    } catch(e) {
      if (seq===this.sequence) { this.failed.set(true); this.fail(e); }
    } finally { if (seq===this.sequence) this.loading.set(false); }
  }

  block() {
    this.clear();
    if (!this.active() || !this.starts || !this.ends || this.starts<this.data().today! ||
        this.ends<=this.starts || this.ends>this.data().horizonEnd!)
      return this.error.set('Choose at least one night within the 180-night window.');
    const reason=this.reason.trim();
    if (reason.length<5 || reason.length>500) return this.error.set('Enter a reason of 5 to 500 characters.');
    const request={version:this.data().version!,starts:this.starts,ends:this.ends,reason};
    return this.write(()=>this.api.blockRoom(this.roomId,request),'Maintenance scheduled.');
  }

  release(entry:BlockHistory) {
    if (!confirm('Release the remaining maintenance nights for '+entry.starts+' to '+entry.ends+'?')) return;
    return this.write(()=>this.api.releaseBlock(entry.id!),'Maintenance released.');
  }

  private async write(action:()=>Observable<unknown>,message:string) {
    if (this.saving() || this.loading()) return;
    this.clear();
    this.saving.set(true);
    this.writing.emit(true);
    try {
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(action());
      this.saved.emit({room:this.roomId,message});
    } catch(e) { this.fail(e); }
    finally { this.saving.set(false); this.writing.emit(false); }
  }

  private fail(e:any) {
    if (e.status===401 || e.status===403) this.access.expire();
    else {
      this.dates=e.error?.dates??[];
      this.references=e.error?.references??[];
      this.error.set(e.error?.detail??'Unable to complete this request. Refresh availability and try again.');
    }
  }
}
