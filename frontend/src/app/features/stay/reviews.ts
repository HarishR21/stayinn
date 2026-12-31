import { StayDate } from '../guest-display';
import { Component, input, inject, signal, OnInit } from '@angular/core';
import { ReviewPage } from '../../api';
import { StayService } from './stay-service';

@Component({
  imports:[StayDate],
  selector:'stay-reviews',
  styleUrls:['../search/search.css','stay.css'],
  template:`
    <h2>Guest reviews</h2>
    <p>Reviews come from guests who stayed here. Ratings are out of five.</p>
    @if(error()){
      <p role="alert">Could not load reviews.</p>
      <button (click)="load(page)">Try again</button>
    } @else if(data(); as reviews) {
      @for(review of reviews.items; track $index) {
        <article>
          <strong><span aria-hidden="true" class="text-amber-700">★ </span>{{review.firstName}} · {{review.rating}} / 5</strong>
          <p>{{review.stayMonth | stayDate}}</p>
          @if(review.text){<p class="feedback">{{review.text}}</p>}
        </article>
      } @empty { <p>No guest reviews yet.</p> }
      @if(page>0) { <button (click)="load(page-1)">Previous reviews</button> }
      @if((page+1)*10<(reviews.totalElements??0)) { <button (click)="load(page+1)">Next reviews</button> }
    } @else { <p role="status">Loading reviews…</p> }
  `
})
export class Reviews implements OnInit {
  private api=inject(StayService);
  id=input.required<string>();
  page=0;
  data=signal<ReviewPage|null>(null);
  error=signal(false);
  ngOnInit(){this.load(0);}
  load(page:number){
    this.page=page;
    this.error.set(false);
    this.data.set(null);
    this.api.reviews(this.id(),page).subscribe({next:value=>this.data.set(value),error:()=>this.error.set(true)});
  }
}
