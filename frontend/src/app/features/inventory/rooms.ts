import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { AuthService, InventoryService, ManagedRoom, ManagedType, RoomEdit } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  selector:'physical-rooms',
  imports:[FormsModule,MatButton],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../hotel/hotel.css'],
  styles:`.fields{grid-template-columns:repeat(auto-fit,minmax(min(100%,11rem),1fr));align-items:end;gap:.8rem}
    .panel{padding:1rem;margin:.65rem 0}
    article.panel{padding:.55rem 1rem;border-radius:.8rem}
    .actions h3{min-width:5rem;margin:.25rem 0}
    .pagination label{display:inline-flex;align-items:center;gap:.6rem;margin:0 auto 0 0;white-space:nowrap}
    .pagination select{width:auto;margin:0;padding:.5rem}
    .pagination span{margin:0}
    .pagination{gap:.5rem}
    .fields input,.fields select{padding:.55rem}`,
  template:`
    @if (draft(); as row) {
      <fieldset class="panel" [disabled]="busy()">
        <legend>{{current?'Edit room':'Add room'}}</legend>
        <div class="fields">
          <label>Room number<input maxlength="40" required [(ngModel)]="row.number" placeholder="A-101"/></label>
          <label>Floor (optional)<input maxlength="40" [(ngModel)]="row.floor"/></label>
          <label>Room type<select [(ngModel)]="row.typeId">
            @for (t of types(); track t.id) { <option [value]="t.id">{{t.name}}{{t.active?'':' (inactive)'}}</option> }
          </select></label>
          <label><input type="checkbox" [(ngModel)]="row.active"/>Active room</label>
        </div>
        <p class="my-3">Changing the type transfers this room. Inactive rooms keep their number.</p>
        <div class="actions">
          <button matButton="filled" (click)="save(row)">{{busy()?'Saving…':'Save room'}}</button>
          <button class="link" (click)="draft.set(null);editing.emit(false)">Cancel</button>
        </div>
      </fieldset>
      @if (error()) { <p role="alert" class="error">{{error()}}</p> }
    } @else {
      <div class="actions section-heading"><h2>Physical rooms</h2><button matButton="filled" [disabled]="!types().length" (click)="open()">Add room</button></div>
      <div class="fields panel">
        <label>Search room number<input [(ngModel)]="query" (ngModelChange)="page=0"/></label>
        <label>Filter by type<select [(ngModel)]="type" (ngModelChange)="page=0">
          <option value="">All types</option>
          @for (t of types(); track t.id) { <option [value]="t.id">{{t.name}}</option> }
        </select></label>
        <label>Filter by floor<input [(ngModel)]="floor" (ngModelChange)="page=0"/></label>
        <label>Room status<select [(ngModel)]="status" (ngModelChange)="page=0">
          <option value="">All rooms</option><option value="true">Active</option><option value="false">Inactive</option>
        </select></label>
      </div>
      @let rows=filtered();
      @for (r of rows.slice(page*size,(page+1)*size); track r.id) {
        <article class="actions panel">
          <h3>{{r.number}}</h3><p>{{name(r.typeId)}} · {{r.floor?'Floor '+r.floor:'No floor'}}</p>
          <span class="badge" [class.active]="r.active">{{r.active?'Active':'Inactive'}}</span>
          <button class="link" [attr.aria-label]="'Edit room '+r.number" (click)="open(r)">Edit</button>
        </article>
      } @empty { <p>No matching rooms.</p> }
      <div class="actions pagination">
        <label>Rows per page<select [(ngModel)]="size" (ngModelChange)="page=0">
          @for (n of [10,25,50]; track n) { <option [ngValue]="n">{{n}}</option> }
        </select></label>
        <button class="link" [disabled]="!page" (click)="page=page-1">Previous</button>
        <span>Page {{page+1}} · {{rows.length}} rooms</span>
        <button class="link" [disabled]="(page+1)*size>=rows.length" (click)="page=page+1">Next</button>
      </div>
    }`
})
export class Rooms {
  readonly items=input.required<ManagedRoom[]>();
  readonly types=input.required<ManagedType[]>();
  readonly hotel=input.required<string>();
  readonly version=input.required<number>();
  readonly editing=output<boolean>();
  readonly saved=output<string>();
  private api=inject(InventoryService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  readonly draft=signal<RoomEdit|null>(null);
  readonly error=signal('');
  readonly busy=signal(false);
  current?:ManagedRoom;
  page=0;
  size=10;
  query='';
  type='';
  floor='';
  status='';

  name(id?:string) { return this.types().find(t=>t.id===id)?.name; }
  filtered() {
    const matches=(text:string|undefined,value:string)=>(text??'').toLowerCase().includes(value.trim().toLowerCase());
    return this.items().filter(r=>matches(r.number,this.query) && matches(r.floor,this.floor)
      && (!this.type || this.type===r.typeId) && (!this.status || String(r.active)===this.status));
  }

  open(r?:ManagedRoom) {
    this.current=r;
    this.error.set('');
    this.editing.emit(true);
    this.draft.set({version:this.version(),typeId:r?.typeId??this.types()[0].id!,number:r?.number??'',
      floor:r?.floor??'',active:r?.active??true});
  }

  async save(row:RoomEdit) {
    if (this.busy()) return;
    if (!/^[a-z0-9]+(-[a-z0-9]+)*$/i.test(row.number.trim()))
      return this.error.set('Use letters and numbers, optionally separated by hyphens.');
    if (this.current && (row.typeId!==this.current.typeId || row.active!==this.current.active) &&
        !confirm('Save '+row.number+' as '+(row.active?'active':'inactive')+' in '+this.name(row.typeId)+'?')) return;
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.current ? this.api.editRoom(this.current.id!,row) : this.api.addRoom(this.hotel(),row));
      this.saved.emit('Room '+row.number+' saved.');
    } catch(e:any) {
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set(e.error?.detail??'Could not save the room. Please try again.');
    } finally { this.busy.set(false); }
  }
}
