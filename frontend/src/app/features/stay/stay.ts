import { Component, computed, inject, signal } from '@angular/core';
import { Reviews } from './reviews';
import { Gallery } from './gallery';
import { Picker, fromSearch } from './picker';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Subject, catchError, startWith, switchMap } from 'rxjs';
import { HotelPage } from '../../api';
import { StayService } from './stay-service';

@Component({
  imports:[RouterLink,Gallery,Reviews,Picker],
  styleUrls:['../search/search.css','stay.css'],
  templateUrl:'stay.html'
})
export default class Stay {
  private api=inject(StayService);
  private route=inject(ActivatedRoute);
  readonly id=this.route.snapshot.paramMap.get('id')!;
  readonly search=this.route.snapshot.queryParams;
  readonly initial=fromSearch(this.route.snapshot.queryParamMap);
  readonly hotel=signal<HotelPage|null>(null);
  readonly covers=computed(()=>this.hotel()?.gallery?.filter(g=>!g.typeId)??[]);
  readonly retry=new Subject<void>();
  readonly error=signal('');

  constructor() {
    this.retry.pipe(startWith(undefined),switchMap(()=>{
      this.error.set('');
      return this.api.details(this.id).pipe(catchError(err=>{
        this.error.set(err.status===404?'This hotel is no longer available.':'Could not load the hotel. Please retry.');
        return EMPTY;
      }));
    }),takeUntilDestroyed()).subscribe(page=>this.hotel.set(page));
  }
}
