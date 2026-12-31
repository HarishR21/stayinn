import { Component, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Subject, debounceTime } from 'rxjs';
import { Amenity } from '../../api';
import { Filters, filters } from './discovery';

@Component({
  selector:'stay-filters',
  imports:[FormsModule],
  styleUrl:'search.css',
  styles:[`
    label,button { margin-top:.75rem; }
    .check{margin-top:.35rem;min-height:2.5rem}
    fieldset{border-top:1px solid var(--line);padding-top:.4rem}
    .range{display:grid;gap:.5rem;grid-template-columns:repeat(2,minmax(0,1fr))}
    .range input{padding-inline:.45rem;width:100%}
    .check { display:flex; align-items:center; gap:.6rem; overflow-wrap:anywhere; }
    .check input { width:1.2rem; height:1.2rem; min-height:0; flex-shrink:0; }
    h2 { font-size:1.2rem; font-weight:700; }
  `],
  template:`
    <h2>Filters</h2>
    <p class="text-sm text-slate-600">Price for the whole stay, including GST</p>
    <div class="range">
    <label>Minimum total (₹)<input inputmode="decimal" [(ngModel)]="draft.minPrice" (ngModelChange)="price.next(true)"/></label>
    <label>Maximum total (₹)<input inputmode="decimal" [(ngModel)]="draft.maxPrice" (ngModelChange)="price.next(true)"/></label>
    </div>
    @if(error()){ <p role="alert">{{error()}}</p> }
    <label>Minimum rating
      <select [(ngModel)]="draft.minRating" (ngModelChange)="changed()">
        <option value="">All ratings</option>
        @for(r of ['3','3.5','4','4.5']; track r){<option [value]="r">{{r}}+</option>}
      </select>
    </label>
    <fieldset class="mt-5">
      <legend class="font-bold">Amenities</legend>
      @for(a of amenities(); track a.id) {
        <label class="check"><input type="checkbox" [checked]="draft.amenityIds.includes(a.id!)"
          (change)="toggle(a.id!)"/>{{a.name}} · {{a.scope==='HOTEL'?'Hotel':a.scope==='ROOM_TYPE'?'Room':'Either'}}</label>
      }
    </fieldset>
    @if(mobile()){ <button class="primary" (click)="apply()">Apply filters</button> }
    <button (click)="clear()">Clear filters</button>
  `
})
export class FilterPanel {
  mobile=input(false);
  amenities=input<Amenity[]>([]);
  update=output<Filters>();
  price=new Subject<boolean>();
  error=signal('');
  route=inject(ActivatedRoute);
  draft=filters(this.route.snapshot.queryParamMap);

  constructor() {
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe(p=>{
      this.price.next(false);
      this.draft=filters(p);
      this.error.set('');
    });
    this.price.pipe(debounceTime(400),takeUntilDestroyed()).subscribe(change=>{ if(change) this.changed(); });
  }

  changed() { if(!this.mobile()) this.apply(); }

  toggle(id:string) {
    const ids=this.draft.amenityIds;
    this.draft.amenityIds=ids.includes(id)?ids.filter(v=>v!==id):[...ids,id];
    this.changed();
  }

  apply() {
    const {minPrice:low,maxPrice:high}=this.draft;
    if([low,high].some(v=>v && !/^[0-9]{1,18}([.][0-9]{1,2})?$/.test(v)))
      return this.error.set('Enter a positive amount or zero with up to two decimal places.');
    const paise=(v:string)=>BigInt(v.split('.')[0]+(v.split('.')[1]??'').padEnd(2,'0'));
    if(low && high && paise(low)>paise(high)) return this.error.set('Minimum exceeds maximum.');
    this.error.set('');
    this.update.emit(this.draft);
  }

  clear() {
    this.draft={minPrice:'',maxPrice:'',minRating:'',amenityIds:[]};
    this.apply();
  }
}
