import { Workspace } from '../partner/workspace';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { InboxPage, NotificationsService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { NotificationBell } from './bell';
import { InboxStore } from './inbox-store';
import Notifications from './notifications';

describe('Notification center',()=>{
  const page:InboxPage={items:[{id:'one',subject:'Booking confirmed',body:'Your stay is confirmed.',
    destination:'/my-trips/one',deliveredAt:'2026-12-31T02:00:00Z'}],unreadCount:12,totalElements:12};
  function setup(id=signal<string|undefined>(undefined)){
    const session=signal<{status:string}|null>({status:'ACTIVE'});
    const expire=vi.fn();
    const api={notifications:vi.fn().mockReturnValue(of(page)),markRead:vi.fn().mockReturnValue(of({})),
      markAllRead:vi.fn().mockReturnValue(of({}))};
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:Workspace,useValue:{id,hotel:()=>undefined,inbox:()=>'/notifications'}},{provide:NotificationsService,useValue:api},
      {provide:GuestAccess,useValue:{session,expire,restricted:()=>session()?.status!=='ACTIVE'}}]});
    const f=TestBed.createComponent(Notifications);
    f.detectChanges();
    f.detectChanges();
    return {api,session,expire,f,store:TestBed.inject(InboxStore)};
  }
  afterEach(()=>vi.useRealTimers());

  it('shows recent messages and restores focus on Escape',()=>{
    setup();
    const bell=TestBed.createComponent(NotificationBell);
    bell.detectChanges();
    const button=bell.nativeElement.querySelector('button');
    expect(button.getAttribute('aria-label')).toContain('12 unread');
    button.click();
    bell.detectChanges();
    expect(bell.nativeElement.querySelector('section').hidden).toBe(false);
    const link=bell.nativeElement.querySelector('a');
    link.focus();
    link.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}));
    bell.detectChanges();
    expect(document.activeElement).toBe(button);
    expect(bell.nativeElement.querySelector('section').hidden).toBe(true);
  });

  it('polls every 30 seconds and cancels outstanding work on logout',()=>{
    vi.useFakeTimers();
    const {store,api,session}=setup();
    const delayed=new Subject<InboxPage>();
    api.notifications.mockReturnValue(delayed);
    vi.advanceTimersByTime(29999);
    expect(api.notifications).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(1);
    expect(delayed.observed).toBe(true);
    session.set(null);
    TestBed.tick();
    expect(delayed.observed).toBe(false);
    expect(store.current()).toBeNull();
    expect(store.count()).toBe(0);
    vi.advanceTimersByTime(60000);
    expect(api.notifications).toHaveBeenCalledTimes(2);
  });

  it('keeps the latest messages separate from subsequent pages and blocks repeated writes',()=>{
    const {api,store,f}=setup();
    expect(f.nativeElement.querySelector('article a').getAttribute('href')).toBe('/my-trips/one');
    api.notifications.mockImplementation((n:number)=>of(n?{...page,items:[]}:page));
    store.load(1);
    expect(store.current()?.items).toEqual([]);
    expect(store.latest()).toEqual(page);
    const pending=new Subject();
    api.markRead.mockReturnValue(pending);
    store.mark('one');
    store.mark('one');
    expect(api.markRead).toHaveBeenCalledTimes(1);
    pending.next({});
    store.mark();
    expect(api.markAllRead).toHaveBeenCalledOnce();
    expect(store.busy()).toBe(false);
  });

  it('scopes pages and mutations, cancels obsolete requests and restores the account inbox',()=>{
    const id=signal<string|undefined>('a');
    const {api,store,f}=setup(id);
    store.load(1);
    expect(api.notifications).toHaveBeenLastCalledWith(1,undefined,undefined,'a');
    store.mark('one');
    expect(api.markRead).toHaveBeenCalledWith('one','a');
    const write=new Subject();
    api.markAllRead.mockReturnValue(write);
    store.mark();
    expect(api.markAllRead).toHaveBeenCalledWith('a');
    const delayed=new Subject<InboxPage>();
    api.notifications.mockReturnValueOnce(delayed);
    id.set('b');
    f.detectChanges();
    expect(write.observed).toBe(false);
    expect(store.count()).toBe(0);
    expect(store.page()).toBe(0);
    expect(api.notifications).toHaveBeenLastCalledWith(0,undefined,undefined,'b');
    id.set(undefined);
    f.detectChanges();
    expect(delayed.observed).toBe(false);
    expect(api.notifications).toHaveBeenLastCalledWith(0,undefined,undefined,undefined);
    expect(store.count()).toBe(12);
  });

  it('recovers from failed writes and clears protected content after denial',()=>{
    const {api,store,expire}=setup();
    api.markAllRead.mockReturnValue(throwError(()=>({status:500})));
    store.mark();
    expect(store.error()).toContain('Retry');
    store.load();
    expect(store.error()).toBe('');
    api.notifications.mockReturnValueOnce(throwError(()=>({status:403}))).mockReturnValueOnce(throwError(()=>({status:401})));
    store.load();
    expect(store.latest()).toBeNull();
    expect(store.error()).toContain('access');
    store.load();
    expect(expire).toHaveBeenCalledOnce();
  });
});
