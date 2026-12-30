import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, CatalogService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Cities } from './cities';
import { Amenities } from './amenities';
import Catalogs from './catalogs';

describe('Admin catalogs',()=>{
  const city={id:'city',name:'Madurai',state:'Tamil Nadu',version:3,active:true};
  const amenity={id:'wifi',name:'Wi-Fi',scope:'BOTH' as const,version:1};
  const page={items:[city],states:['Tamil Nadu'],page:0,size:10,totalElements:1};
  const fail=(status:number,code='')=>throwError(()=>({status,error:{detail:'Please review',code}}));
  function setup() {
    const api={
      listCities:vi.fn().mockReturnValue(of(page)),addCity:vi.fn().mockReturnValue(of(city)),
      editCity:vi.fn().mockReturnValue(of(city)),deactivateCity:vi.fn().mockReturnValue(of(city)),
      listAmenities:vi.fn().mockReturnValue(of({...page,items:[amenity]})),
      addAmenity:vi.fn().mockReturnValue(of(amenity)),editAmenity:vi.fn().mockReturnValue(of(amenity))
    };
    const access={expire:vi.fn()};
    TestBed.configureTestingModule({providers:[
      {provide:AuthService,useValue:{csrf:()=>of({})}},
      {provide:CatalogService,useValue:api},{provide:GuestAccess,useValue:access}
    ]});
    return {api,access};
  }

  async function mount<T extends Cities|Amenities>(type:new()=>T) {
    const fixture=TestBed.createComponent(type);
    await fixture.whenStable();
    fixture.detectChanges();
    const dialog=fixture.nativeElement.querySelector('dialog');
    dialog.showModal=vi.fn();
    dialog.close=vi.fn();
    return fixture.componentInstance;
  }

  it('loads cities first and keeps amenities lazy',async()=>{
    const {api}=setup();
    const fixture=TestBed.createComponent(Catalogs);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('Amenities');
    expect(api.listCities).toHaveBeenCalled();
    expect(api.listAmenities).not.toHaveBeenCalled();
  });

  it('preserves applied filters, handles empty pages and validates the city form',async()=>{
    const {api}=setup();
    const view=await mount(Cities);
    view.filters.patchValue({search:'  Mad ',size:25,filter:'ACTIVE'});
    await view.load();
    view.filters.patchValue({search:'unsaved'});
    api.listCities.mockReturnValueOnce(of({...page,items:[]}));
    await view.load(1,false);
    expect(api.listCities).toHaveBeenLastCalledWith('Mad','ACTIVE',0,25);
    view.open();
    view.form.patchValue({name:'   '});
    await view.save();
    expect(api.addCity).not.toHaveBeenCalled();
    view.form.setValue({name:city.name,state:city.state});
    api.addCity.mockReturnValueOnce(fail(409,'CITY_EXISTS'));
    await view.save();
    expect(view.dialogError()).toBe('Please review');
    await view.save();
    expect(view.notice()).toBe('City added.');
    view.open(city);
    await view.save();
    expect(api.editCity).toHaveBeenCalledWith(city.id,{name:city.name,state:city.state,version:3});
  });

  it('uses separate status commands, handles stale records and expires the session',async()=>{
    const {api,access}=setup();
    const view=await mount(Cities);
    view.open(city,true);
    await view.save();
    expect(api.deactivateCity).toHaveBeenCalledWith(city.id,{version:3});
    view.open({...city,active:false},true);
    api.editCity.mockReturnValueOnce(fail(409,'CATALOG_STALE'));
    await view.save();
    expect(view.error()).toBe('Please review');
    expect(api.editCity).toHaveBeenCalledWith(city.id,{version:3,active:true});
    api.listCities.mockReturnValueOnce(fail(500));
    await view.load();
    expect(view.data()).toBeNull();
    api.listCities.mockReturnValueOnce(fail(401));
    await view.load();
    expect(access.expire).toHaveBeenCalled();
  });

  it('requires a scope and preserves the reviewed version on edits',async()=>{
    const {api,access}=setup();
    const view=await mount(Amenities);
    view.open();
    await view.save();
    expect(api.addAmenity).not.toHaveBeenCalled();
    view.form.setValue({name:amenity.name,scope:'BOTH'});
    await view.save();
    expect(view.notice()).toBe('Amenity added.');
    view.open(amenity);
    view.form.patchValue({scope:'ROOM_TYPE'});
    await view.save();
    expect(api.editAmenity).toHaveBeenCalledWith(amenity.id,{name:amenity.name,scope:'ROOM_TYPE',version:1});
    view.open(amenity);
    api.editAmenity.mockReturnValueOnce(fail(403));
    await view.save();
    expect(access.expire).toHaveBeenCalled();
  });
});
