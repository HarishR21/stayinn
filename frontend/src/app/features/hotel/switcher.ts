import { operational, sections } from '../partner/workspace';
import { Component, inject, input, signal } from '@angular/core';
import { TitleCasePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { HotelsService, Portfolio } from '../../api';
import { GuestAccess } from '../../core/guest-access';

@Component({
  selector:'hotel-switcher',
  imports:[RouterLink,TitleCasePipe],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css'],
  styles:`details.panel{margin:0;border:0;padding:.3rem}
    .picker{position:absolute;right:0;top:100%;width:min(100%,32rem);background:white;box-shadow:var(--shadow);padding:1rem;border-radius:1rem;max-height:62dvh;overflow:auto;overflow-wrap:anywhere}
    .picker a{padding:.55rem 0;border-bottom:1px solid var(--line)}
  `,
  template:`
    <details #menu class="panel" (toggle)="menu.open && search(query.value)">
      <summary class="link">Switch hotel</summary>
      <div class="picker"><form (submit)="$event.preventDefault();search(query.value)">
        <label>Search my hotels<input #query maxlength="150" placeholder="Hotel or city" /></label>
        <button class="link" [disabled]="busy()">Search</button>
      </form>
      @if (busy()) { <p role="status">Loading hotels…</p> }
      @else if (error()) { <p role="alert">{{error()}}</p> }
      @else if (result(); as page) {
        @for (hotel of page.items; track hotel.id) {
          <a class="link block" [routerLink]="destination(hotel)"
            [attr.aria-current]="hotel.id===current()?'page':null" (click)="menu.open=false">
            {{hotel.name}} · {{hotel.city}} · {{hotel.status?.replace('_',' ') | titlecase}}
            @if (hotel.id===current()) { (current) }
          </a>
        } @empty { <p>No matching hotels.</p> }
        <div class="actions">
          <button class="link" [disabled]="!page.page" (click)="search(applied,page.page!-1)">Previous</button>
          <button class="link" [disabled]="(page.page!+1)*page.size! >= page.totalElements!" (click)="search(applied,page.page!+1)">Next</button>
        </div>
      }
    </div></details>`
})
export class Switcher {
  readonly current=input.required<string>();
  readonly section=input('');
  destination(hotel:import('../../api').HotelRow) {
    const path=['/partner/hotels',hotel.id];
    if(this.section()==='notifications' || (operational(hotel) && sections.some(([key])=>key===this.section())))
      path.push(this.section());
    return path;
  }
  private api=inject(HotelsService);
  private access=inject(GuestAccess);
  readonly busy=signal(false);
  readonly result=signal<Portfolio|null>(null);
  readonly error=signal('');
  applied='';

  async search(query:string,page=0) {
    if (this.busy()) return;
    this.applied=query.trim();
    this.busy.set(true);
    this.error.set('');
    try { this.result.set(await firstValueFrom(this.api.listHotels(this.applied,'',page,10))); }
    catch (e:any) {
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load hotels. Search again.');
    } finally { this.busy.set(false); }
  }
}
