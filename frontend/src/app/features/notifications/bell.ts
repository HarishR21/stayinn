import { Component, ElementRef, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { InboxStore } from './inbox-store';

@Component({
  selector:'app-notification-bell',
  imports:[RouterLink],
  host:{
    '(document:click)':'outside($event.target)',
    '(document:focusin)':'outside($event.target)',
  },
  template:`
    <div (keydown.escape)="open.set(false);bell.focus()">
    <button #bell type="button" class="bell" [attr.aria-expanded]="open()" aria-controls="recent"
      [attr.aria-label]="'Notifications, '+store.count()+' unread'" (click)="open.set(!open())">
      <svg width="23" height="23" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"
        stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M5 10a7 7 0 0 1 14 0c0 4 1 5 2 7H3c1-2 2-3 2-7ZM10 20a2.5 2.5 0 0 0 4 0"/>
      </svg>
      @if(store.count()){<span>{{store.count()>99?'99+':store.count()}}</span>}
    </button>
    <section id="recent" [hidden]="!open()" aria-label="Recent notifications">
      <strong>{{store.workspace.hotel()?.name || 'Notifications'}}</strong>
      @if(store.error()){<p role="alert">{{store.error()}} <button (click)="store.load()">Retry</button></p>}
      @else if(store.latest();as data){
        @for(item of data.items?.slice(0,3);track item.id){
          <p [class.new]="!item.readAt">@if(item.hotelName && !store.workspace.id()){ {{item.hotelName}} · }{{item.subject}}</p>
        } @empty {<p>No notifications yet.</p>}
      } @else {<p role="status">Loading notifications…</p>}
      <a [routerLink]="store.workspace.inbox()" (click)="open.set(false);bell.focus()">{{store.workspace.id()?'View hotel notifications':'View all notifications'}}</a>
    </section>
    </div>
  `,
  styles:`
    :host-context(.work) section{position:fixed;right:1rem;top:3.8rem}
    :host{position:relative;align-self:center}
    button{cursor:pointer}
    .bell{position:relative;display:grid;place-items:center;width:44px;height:44px;border-radius:50%;background:#edf5ff}
    .bell:hover,.bell[aria-expanded=true]{background:#dbeafe}
    span{position:absolute;top:-3px;right:-4px;background:#005cc5;color:white;border-radius:1rem;padding:2px 6px;font-size:.72rem}
    section{background:white;border:1px solid #d7e2f3;border-radius:1rem;padding:1.2rem;position:absolute;right:0;top:100%;
      width:min(20rem,90vw);box-shadow:0 12px 40px #09224e26;z-index:10;font-size:.94rem;overflow-wrap:anywhere}
    p{margin:.8rem 0;font-weight:400}
    .new{font-weight:700}
    .new::before{content:'● ';color:#005cc5}
    a,p button{color:#005cc5;text-decoration:underline}
    @media(max-width:1200px){:host{position:static}section{right:4vw}}
  `
})
export class NotificationBell {
  protected store=inject(InboxStore);
  protected open=signal(false);
  private host=inject(ElementRef);
  protected outside(target:EventTarget|null){
    if(!this.host.nativeElement.contains(target)) this.open.set(false);
  }
}
