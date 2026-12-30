import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, CatalogService, HotelsService, InventoryService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import Management from './management';
import { Rooms } from './rooms';
import { Types } from './types';

describe('Room management',()=>{
  const type={id:'t',name:'Suite',description:'View',occupancy:8,adults:8,children:4,images:['original'],
    active:true,price:'12.50',amenities:['a'],count:1};
  const room={id:'r',typeId:'t',number:'A-001',floor:'Ground',active:true};
  function setup() {
    const api={listRoomTypes:vi.fn().mockReturnValue(of({hotelName:'Inn',version:3,items:[type]})),
      listRooms:vi.fn().mockReturnValue(of({version:3,items:[room]})),
      addRoomType:vi.fn().mockReturnValue(of(null)),editRoomType:vi.fn().mockReturnValue(of(null)),
      addRoom:vi.fn().mockReturnValue(of(null)),editRoom:vi.fn().mockReturnValue(of(null))};
    const expire=vi.fn();
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:InventoryService,useValue:api},
      {provide:AuthService,useValue:{csrf:()=>of(null)}},{provide:GuestAccess,useValue:{expire}},
      {provide:HotelsService,useValue:{}},{provide:CatalogService,useValue:{listAmenities:()=>of({items:[]})}}]});
    return {api,expire};
  }
  afterEach(()=>vi.restoreAllMocks());

  it('renders room amenities returned after the editor has opened',async()=>{
    setup();
    const response=new Subject<any>();
    vi.spyOn(TestBed.inject(CatalogService),'listAmenities').mockReturnValue(response);
    const fixture=TestBed.createComponent(Types);
    fixture.componentRef.setInput('items',[]);
    fixture.componentRef.setInput('version',3);
    fixture.componentRef.setInput('hotel','h');
    const pending=fixture.componentInstance.open();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No amenities');
    response.next({items:[{name:'Balcony',id:'b'}],totalElements:1});
    await pending;
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Balcony');
  });

  it('renders both editors, paginates and returns to the list on cancel',async()=>{
    const {api}=setup();
    api.listRooms.mockReturnValue(of({version:3,items:Array.from({length:11},(_,i)=>({
      ...room,id:'room'+i,number:'B-'+i
    }))}));
    const fixture=TestBed.createComponent(Management);
    const host=fixture.nativeElement as HTMLElement;
    const click=async(label:string)=>{
      const button=Array.from(host.querySelectorAll('button')).find(b=>
        b.getAttribute('aria-label')===label || b.textContent.trim()===label);
      expect(button,label).toBeDefined();
      button!.click();
      await fixture.whenStable();
    };
    await fixture.whenStable();
    await click('Edit Suite');
    expect(host.querySelector('textarea')?.value).toBe('View');
    await click('Cancel');
    await click('Physical rooms');
    expect(host.querySelectorAll('physical-rooms article')).toHaveLength(10);
    await click('Next');
    expect(host.querySelectorAll('physical-rooms article')).toHaveLength(1);
    await click('Previous');
    await click('Edit room B-0');
    expect(host.querySelector('physical-rooms input')?.getAttribute('placeholder')).toBe('A-101');
    await click('Cancel');
    await click('Add room');
    await click('Save room');
    expect(host.textContent).toContain('Use letters');
    await click('Cancel');
    await click('Room types');
    await click('Add room type');
    await click('Save room type');
    expect(host.textContent).toContain('Enter a name');
  });

  it('clears the old hotel and refuses mixed revisions',async()=>{
    const {api,expire}=setup();
    const params=new BehaviorSubject(convertToParamMap({id:'first'}));
    vi.spyOn(TestBed.inject(ActivatedRoute),'paramMap','get').mockReturnValue(params);
    const slow=new Subject<unknown>();
    api.listRooms.mockReturnValueOnce(slow);
    const fixture=TestBed.createComponent(Management);
    const view=fixture.componentInstance;
    params.next(convertToParamMap({id:'second'}));
    await Promise.resolve();
    slow.next({version:1}); slow.complete();
    await fixture.whenStable();
    expect(view.id).toBe('second');
    expect(view.rooms).toEqual([room]);
    view.editing=true;
    vi.spyOn(window,'confirm').mockReturnValue(false);
    expect(view.canLeave()).toBe(false);
    api.listRooms.mockReturnValueOnce(of({version:4}));
    await view.load();
    expect(view.error()).toContain('changed');
    expect(view.rooms).toEqual([]);
    api.listRooms.mockReturnValueOnce(throwError(()=>({status:403})));
    await view.load();
    expect(expire).toHaveBeenCalled();
  });

  it('suggests both limits and submits only valid type edits',async()=>{
    const {api}=setup();
    const fixture=TestBed.createComponent(Types);
    fixture.componentRef.setInput('items',[type]);
    fixture.componentRef.setInput('version',3);
    fixture.componentRef.setInput('hotel','h');
    const view=fixture.componentInstance;
    await view.open();
    const row=view.draft()!;
    view.suggest(row,8);
    expect([row.adults,row.children]).toEqual([8,8]);
    await view.save(row);
    expect(view.error()).toContain('name');
    Object.assign(row,{name:'New',description:'Ocean',price:'0.00'});
    await view.save(row);
    expect(view.error()).toContain('positive');
    row.price='2.01'; row.children=9;
    await view.save(row);
    expect(api.addRoomType).not.toHaveBeenCalled();
    row.children=4;
    await view.save(row);
    expect(api.addRoomType).toHaveBeenCalledWith('h',row,[]);
    view.close();
    await view.open(type);
    view.draft()!.images.pop();
    expect(type.images).toEqual(['original']);
    api.editRoomType.mockReturnValueOnce(throwError(()=>({status:409,error:{detail:'Capacity conflict'}})));
    await view.save(view.draft()!);
    expect(view.error()).toBe('Capacity conflict');
    view.close();
    expect(view.draft()).toBeNull();
  });

  it('filters rooms, validates identifiers and confirms transfers',async()=>{
    const {api}=setup();
    const fixture=TestBed.createComponent(Rooms);
    fixture.componentRef.setInput('items',[room,{...room,id:'s',number:'B-02',active:false}]);
    fixture.componentRef.setInput('types',[type,{id:'u',name:'Double'}]);
    fixture.componentRef.setInput('version',3);
    fixture.componentRef.setInput('hotel','h');
    const view=fixture.componentInstance;
    view.query='a-0'; view.floor='ground'; view.type='t'; view.status='true';
    expect(view.filtered()).toEqual([room]);
    view.open();
    const row=view.draft()!;
    row.number='A--B';
    await view.save(row);
    expect(api.addRoom).not.toHaveBeenCalled();
    row.number='007';
    await view.save(row);
    expect(api.addRoom).toHaveBeenCalledWith('h',row);
    view.open(room);
    const moved=view.draft()!;
    moved.typeId='u';
    vi.spyOn(window,'confirm').mockReturnValueOnce(false).mockReturnValue(true);
    await view.save(moved);
    expect(api.editRoom).not.toHaveBeenCalled();
    api.editRoom.mockReturnValueOnce(throwError(()=>({status:409,error:{detail:'Reserved'}})));
    await view.save(moved);
    expect(view.error()).toBe('Reserved');
    await view.save(moved);
    expect(api.editRoom).toHaveBeenCalledWith('r',moved);
  });
});
