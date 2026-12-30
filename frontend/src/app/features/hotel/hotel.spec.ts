import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, CatalogService, HotelsService, Listing } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import Hotels from '../partner/hotels';
import Detail from './detail';
import { Options } from './fields';
import { Photos, PhotoPicker } from './photos';
import { newType, RoomEditor, roomError } from './rooms';
import Wizard from './wizard';

describe('Hotel submissions',()=>{
  const fail=(status:number)=>throwError(()=>({status}));
  const listing=():Listing=>({name:'Bay',description:'On the coast',cityId:'c',zone:'Asia/Kolkata',address:'Quay',
    pin:'400001',phone:'1234567890',email:'desk@example.test',images:['cover'],amenities:['a'],
    types:[{...newType(),name:'Suite',description:'Balcony',rooms:[{number:'001'}],price:'1.99'}]});
  function setup(id?:string,admin=false) {
    const detail={hotel:{status:'REJECTED',id,version:3,reason:'Change name'},listing:listing(),amenityNames:{a:'Pool'}};
    const api={hotelDetail:vi.fn().mockReturnValue(of(detail)),listHotels:vi.fn().mockReturnValue(of({items:[]})),
      submitHotel:vi.fn().mockReturnValue(of({hotelId:'new'})),resubmitHotel:vi.fn().mockReturnValue(of({hotelId:id})),
      rejectHotel:vi.fn().mockReturnValue(of(null)),approveHotel:vi.fn().mockReturnValue(of(null))};
    const catalog={listCities:vi.fn().mockReturnValueOnce(of({items:[{id:'first'}],totalElements:2}))
        .mockReturnValue(of({items:[{id:'c',name:'Pune',state:'Maharashtra'}],totalElements:2})),
      listAmenities:vi.fn().mockReturnValue(of({items:[{id:'a',scope:'BOTH',name:'Pool'},{id:'b',scope:'HOTEL'},{id:'r',scope:'ROOM_TYPE'}]}))};
    const expire=vi.fn();
    TestBed.configureTestingModule({providers:[provideRouter([]),Photos,
      {provide:HotelsService,useValue:api},{provide:CatalogService,useValue:catalog},
      {provide:GuestAccess,useValue:{expire}},{provide:AuthService,useValue:{csrf:()=>of({})}}]});
    const route=TestBed.inject(ActivatedRoute);
    Object.assign(route.snapshot,{params:id?{id}:{},data:{admin}});
    vi.spyOn(route.snapshot,'paramMap','get').mockReturnValue(convertToParamMap(id?{id}:{}));
    const navigate=vi.spyOn(TestBed.inject(Router),'navigate').mockResolvedValue(true);
    return {api,catalog,expire,navigate,detail};
  }

  it('rejects invalid types and caps without losing the room numbers',()=>{
    const type=listing().types[0];
    for (const list of [[],[newType()],[type,{...type,name:' Suite '}],[{...type,price:'0'}],
        [{...type,adults:3}],[{...type,children:0,adults:0}],[{...type,rooms:[]}]]) expect(roomError(list)).toBeTruthy();
    expect(roomError([type])).toBe('');
    setup();
    const fixture=TestBed.createComponent(RoomEditor);
    fixture.componentRef.setInput('types',[type]);
    fixture.componentRef.setInput('options',[]);
    const editor=fixture.componentInstance;
    editor.addType();
    const other=editor.types()[1];
    const batch=document.createElement('input');
    for (const bad of ['101,001','G01,g01','1..800','203..201','A--1']) {
      batch.value=bad;
      editor.addRooms(other,batch,'');
      expect(other.rooms).toEqual([]);
    }
    batch.value='002..003, A-101, G01';
    editor.addRooms(other,batch,' Ground ');
    expect(other.rooms.map(r=>r.number)).toEqual(['002','003','A-101','G01']);
    expect(other.rooms[0].floor).toBe('Ground');
    editor.remove(1);
    expect(editor.types()).toEqual([type]);
  });

  it('toggles amenities and maps only selected file references in order',()=>{
    setup();
    const options=TestBed.createComponent(Options);
    options.componentRef.setInput('selected',['a']);
    options.componentInstance.toggle('a');
    options.componentInstance.toggle('b');
    expect(options.componentInstance.selected()).toEqual(['b']);
    const fixture=TestBed.createComponent(PhotoPicker);
    const row=listing();
    fixture.componentRef.setInput('items',row.images);
    fixture.componentRef.setInput('hotel',true);
    const picker=fixture.componentInstance;
    const choose=(files:Partial<File>[])=>picker.choose({files,value:''} as unknown as HTMLInputElement);
    choose(Array(10).fill({}));
    expect(picker.error()).toContain('Too many');
    choose([{type:'image/jpeg',size:5242881}]);
    expect(picker.error()).toContain('5 MB');
    const file={type:'image/jpeg',size:355240};
    const revoke=vi.fn();
    vi.stubGlobal('URL',class extends URL { static override createObjectURL=()=> 'blob:cover'; static override revokeObjectURL=revoke; });
    try {
      choose([file]);
      picker.move(1);
      expect(picker.photos.src(row.images[0])).toBe('blob:cover');
      expect(picker.photos.src(row.images[1])).toBe('/api/v1/images/cover');
      const result=picker.photos.prepare(row);
      expect(result.files).toEqual([file]);
      expect(result.listing.images).toEqual(['upload:0','cover']);
      picker.remove(0);
      expect(revoke).toHaveBeenCalledWith('blob:cover');
    } finally { vi.unstubAllGlobals(); }
  });

  it('loads all pages, validates each step and prevents double submission',async()=>{
    const {api,catalog,navigate}=setup();
    const fixture=TestBed.createComponent(Wizard);
    const view=fixture.componentInstance;
    await fixture.whenStable();
    expect(catalog.listCities).toHaveBeenCalledTimes(2);
    expect(view.hotelOptions.map(a=>a.id)).toEqual(['a','b']);
    expect(view.roomOptions.map(a=>a.id)).toEqual(['a','r']);
    const section=document.createElement('div');
    const next=()=>view.move(1,section);
    next();
    expect(view.step()).toBe(0);
    view.value={...listing(),latitude:0,images:[],types:[]};
    next();
    expect(view.error()).toContain('coordinates');
    view.value.longitude=0;
    next(); next();
    expect(view.error()).toContain('photo');
    view.value.images=['cover'];
    next(); next();
    expect(view.error()).toContain('room type');
    view.value.types=listing().types;
    next();
    expect(view.step()).toBe(3);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Pool');
    await Promise.all([view.submit(),view.submit()]);
    expect(api.submitHotel).toHaveBeenCalledTimes(1);
    expect(navigate).toHaveBeenCalledWith(['/partner/hotels','new']);
  });

  it('retains the rejected revision and handles stale data and expired sessions',async()=>{
    const {api,expire}=setup('h');
    const fixture=TestBed.createComponent(Wizard);
    await fixture.whenStable();
    const view=fixture.componentInstance;
    expect(view.reason).toBe('Change name');
    api.resubmitHotel.mockReturnValueOnce(fail(409));
    await view.submit();
    expect(view.error()).toContain('changed');
    await view.submit();
    expect(api.resubmitHotel).toHaveBeenCalledWith('h',expect.objectContaining({version:3,listing:listing()}),[]);
    api.hotelDetail.mockReturnValueOnce(of({hotel:{status:'APPROVED'}})).mockReturnValueOnce(fail(403));
    await view.load();
    expect(view.error()).toContain('Only rejected');
    await view.load();
    expect(expire).toHaveBeenCalled();
  });

  it('requires a reason, passes the reviewed version and removes stale actions',async()=>{
    const {api,expire,detail}=setup('h',true);
    detail.hotel.status='PENDING_APPROVAL';
    const fixture=TestBed.createComponent(Detail);
    await fixture.whenStable();
    const view=fixture.componentInstance;
    view.reject=true;
    view.reason='   a  ';
    await view.decide();
    expect(api.rejectHotel).not.toHaveBeenCalled();
    view.reason='  Change the name  ';
    await view.decide();
    expect(api.rejectHotel).toHaveBeenCalledWith('h',{version:3,reason:'Change the name'});
    view.reject=false;
    api.approveHotel.mockReturnValueOnce(fail(409));
    await view.decide();
    expect(api.approveHotel).toHaveBeenCalledWith('h',{version:3});
    expect(view.data()).toBeNull();
    expect(view.error()).toContain('Refresh');
    api.hotelDetail.mockReturnValueOnce(fail(401));
    await view.load();
    expect(expire).toHaveBeenCalled();
  });

  it('defaults Admin to pending and keeps applied filters stable across pages',async()=>{
    const {api,expire}=setup(undefined,true);
    const fixture=TestBed.createComponent(Hotels);
    await fixture.whenStable();
    const view=fixture.componentInstance;
    view.filters.controls.search.setValue('unsaved');
    await view.load(1,false);
    expect(api.listHotels).toHaveBeenLastCalledWith('','PENDING_APPROVAL',1,10);
    api.listHotels.mockReturnValueOnce(fail(500)).mockReturnValueOnce(fail(403));
    await view.load();
    expect(view.error()).toContain('Unable');
    await view.load();
    expect(expire).toHaveBeenCalled();
  });
});
