import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { GuestAccess } from '../../core/guest-access';
import { FrontDeskService } from '../../api';
import { Occupancy } from './occupancy';

it('searches contacts and named occupants and clears stale room data before retry',async()=>{
  const roomOccupancy=vi.fn().mockReturnValueOnce(of([
    {roomId:'1',number:'101',typeName:'Suite',occupants:'Anu',contact:'Ravi',status:'OCCUPIED'},
    {roomId:'2',number:'102',typeName:'Standard',status:'VACANT'}
  ])).mockReturnValue(throwError(()=>({status:403})));
  const expire=vi.fn();
  TestBed.configureTestingModule({providers:[{provide:GuestAccess,useValue:{expire}},
    {provide:FrontDeskService,useValue:{roomOccupancy}}]});
  const f=TestBed.createComponent(Occupancy);
  f.componentRef.setInput('hotel','hotel');
  f.detectChanges();
  await f.whenStable();
  const view=f.componentInstance;
  expect(roomOccupancy).toHaveBeenCalledWith('hotel');
  for(const term of ['101','ravi','ANU']){
    view.term.set(term);
    expect(view.filtered().map(r=>r.number)).toEqual(['101']);
  }
  view.term.set('');
  view.type.set('Suite');
  view.status.set('VACANT');
  expect(view.filtered()).toEqual([]);
  await view.load();
  expect(view.rooms()).toEqual([]);
  expect(view.error()).toBe(true);
  expect(expire).toHaveBeenCalled();
});
