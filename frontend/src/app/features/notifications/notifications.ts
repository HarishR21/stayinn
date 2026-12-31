import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { InboxStore } from './inbox-store';

@Component({
  imports:[DatePipe,RouterLink],
  template:`
    <header>
      <div class="inbox-icon" aria-hidden="true">
        <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 5h18v14H3z M3 5l9 8 9-8"/></svg>
      </div>
      <div>
        <h1>Notifications</h1>
        @if(store.workspace.hotel();as row){<p>Only updates for {{row.name}}</p>}
        @if(store.latest()){<p role="status">{{store.count()}} unread</p>}
      </div>
      <button (click)="store.mark()" [disabled]="!store.count() || store.busy()">{{store.workspace.id()?'Mark hotel updates as read':'Mark all as read'}}</button>
    </header>
    @if(store.error()){
      <p role="alert">{{store.error()}} <button (click)="store.load()">Retry</button></p>
    } @else if(store.current();as data){
      @for(item of data.items;track item.id;let i=$index){
        @let day = item.deliveredAt | date:'mediumDate';
        @if(i===0 || day!==(data.items?.[i-1]?.deliveredAt | date:'mediumDate')){
          <p class="day">{{day}}</p>
        }
        <article [class.unread]="!item.readAt">
          <div>
            <h2>
              <svg aria-hidden="true" width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7">
                @if(item.destination?.startsWith('/my-trips')){
                  <path d="M3 6h18v15H3zM3 11h18M8 3v6m8-6v6M8 16l3 2 5-5"/>
                } @else {
                  <path d="M2 5h20v14H2zM2 5l10 8L22 5"/>
                }
              </svg>{{item.subject}}
            </h2>
            <time [attr.datetime]="item.deliveredAt">{{item.deliveredAt | date:'shortTime'}}</time>
          </div>
          @if(item.hotelName && !store.workspace.id()){<strong>{{item.hotelName}}</strong>}
          @if(item.destination?.startsWith('/my-trips/')){<span class="category">Your stay</span>}
          <p>{{item.body}}</p>
          <div>
            @if(item.destination){<a [routerLink]="item.destination">{{item.destination.startsWith('/my-trips/')?'View booking':'View details'}}<span class="sr-only"> for {{item.subject}}</span></a>}
            @if(!item.readAt){<button (click)="store.mark(item.id)" [disabled]="store.busy()">Mark as read</button>}
            @else {<span>Read</span>}
          </div>
        </article>
      } @empty {<div class="empty"><h2>No notifications yet.</h2><p>{{store.workspace.id()?'Updates for this hotel will appear here.':'Your booking and account updates will appear here.'}} Open the bell for your latest messages.</p></div>}
      @if(store.page() || data.totalElements!>10){
        <nav aria-label="Notification pages">
          <button (click)="store.load(store.page()-1)" [disabled]="!store.page() || store.busy()">Previous</button>
          Page {{store.page()+1}}
          <button (click)="store.load(store.page()+1)" [disabled]="(store.page()+1)*10>=data.totalElements! || store.busy()">Next</button>
        </nav>
      }
    } @else {<p class="guest-loading" role="status">Loading notifications…</p>}
  `,
  styles:`
    :host{width:min(100%,52rem);min-width:0;margin:1.5rem auto;overflow-wrap:anywhere}
    header,article div,nav{display:flex;align-items:center;justify-content:space-between;gap:.5rem;flex-wrap:wrap}
    header{margin-bottom:1.5rem;justify-content:flex-start;gap:1rem}
    header button{margin-left:auto}
    .inbox-icon{display:grid;place-items:center;width:3.2rem;height:3.2rem;background:#dfedff;border-radius:1rem}
    .inbox-icon svg{margin:0}
    article:not(.unread){box-shadow:none}
    .day{display:flex;gap:.8rem;align-items:center}
    .day:after{content:'';height:1px;flex:1;background:var(--line)}
    @media(max-width:500px){.inbox-icon{display:none}header button{margin-left:0}}
    h1{font:800 clamp(1.8rem,4vw,2.6rem)/1.3 'Plus Jakarta Sans Variable',sans-serif;letter-spacing:-.04em}
    h2{font-weight:700;font-size:1.06rem}
    .category{display:inline-block;margin-top:.55rem;padding:.2rem .55rem;border-radius:.5rem;background:#deefe9;color:#105646;font-weight:650}
    .empty{padding:3rem 1rem;text-align:center;background:var(--wash);border-radius:1rem}
    .day{font-weight:650;color:var(--muted);margin:1.5rem 0 .7rem}
    .empty p{color:var(--muted);max-width:46ch;margin:.75rem auto}
    svg{display:inline-block;vertical-align:middle;margin-right:.6rem;color:var(--action)}
    article{background:white;box-shadow:var(--shadow);padding:1.4rem;border:1px solid #d6e3f3;border-radius:1rem;margin-bottom:.8rem}
    .unread h2::before{content:"●";color:var(--action);margin-right:.5rem}
    .unread{background:#f0f7ff;border-left:4px solid #005cc5}
    article p{margin:.6rem 0;color:#334b6e}
    time,span,header p{font-size:.875rem;color:#485e7d}
    button,a{cursor:pointer;font-weight:650;color:#005cc5;padding:.55rem 0}
    button:disabled{color:#65758c;cursor:default}
    button:enabled:hover,a{text-decoration:underline}
    header button:enabled{background:#005cc5;color:white;padding:.7rem 1rem;border-radius:2rem}
  `
})
export default class Notifications {
  protected store=inject(InboxStore);
}
