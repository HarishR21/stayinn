import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, CatalogService, Coupon, CouponsService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import Coupons from './coupons';

describe('Coupon administration',()=>{
  const row:Coupon={id:'a',code:'SAVE',active:true,version:4,locked:true,
    terms:{kind:'FLAT',amount:'25.00',nights:2,startsAt:'2027-01-01T00:00:00Z'}};
  async function setup(){
    const api={listCoupons:vi.fn().mockReturnValue(of({items:[row],page:0,totalElements:1,size:10})),
      createCoupon:vi.fn().mockReturnValue(of(row)),editCoupon:vi.fn().mockReturnValue(of(row)),
      activateCoupon:vi.fn().mockReturnValue(of(row)),deactivateCoupon:vi.fn().mockReturnValue(of(row))};
    TestBed.configureTestingModule({providers:[{provide:AuthService,useValue:{csrf:()=>of({})}},
      {provide:CouponsService,useValue:api},{provide:CatalogService,useValue:{}},
      {provide:GuestAccess,useValue:{expire:vi.fn()}}]});
    const f=TestBed.createComponent(Coupons);
    await f.whenStable();
    const dialog=f.nativeElement.querySelector('dialog');
    dialog.showModal=vi.fn();
    dialog.close=vi.fn();
    return {api,f,c:f.componentInstance,dialog};
  }

  it('filters active codes and sends capped decimal terms and UTC dates',async()=>{
    const {api,c,f}=await setup();
    c.filters.patchValue({search:' save ',filter:'ACTIVE'});
    await c.load();
    expect(api.listCoupons).toHaveBeenCalledWith('save','ACTIVE',0,10);
    c.open();
    c.form.patchValue({code:' TEST ',kind:'PERCENT',amount:'20.50',cap:'500',minimum:'100',
      startsAt:'2027-01-01T05:30',endsAt:'2027-01-02T05:30',guestLimit:'1',totalLimit:'5'});
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Maximum discount');
    await c.save();
    expect(api.createCoupon).toHaveBeenCalledWith({code:'TEST',active:false,terms:{
      kind:'PERCENT',amount:'20.50',cap:'500',minimum:'100',guestLimit:1,totalLimit:5,
      startsAt:'2027-01-01T00:00:00.000Z',endsAt:'2027-01-02T00:00:00.000Z'}});
  });

  it('rejects malformed terms before submission',async()=>{
    const {api,c}=await setup();
    for(const invalid of [{code:'a b'},{amount:'0'},{amount:'1.001'},{kind:'PERCENT' as const,cap:''},
        {kind:'PERCENT' as const,amount:'101',cap:'50'},{minimum:'-1'},{nights:'31'},
        {guestLimit:'3',totalLimit:'2'},{totalLimit:'1.5'},{endsAt:'2027-01-01T00:00',startsAt:'2027-01-01T00:00'}]){
      c.open();
      c.form.patchValue({code:'SAVE',amount:'12',...invalid});
      await c.save();
      expect(c.dialogError()).toBeTruthy();
    }
    expect(api.createCoupon).not.toHaveBeenCalled();
  });

  it('locks financial controls, preserves dates and explains conflicts',async()=>{
    const {api,c,f,dialog}=await setup();
    c.open(row);
    f.detectChanges();
    expect(dialog.querySelector('fieldset').disabled).toBe(true);
    expect(c.form.controls.startsAt.value).toContain('05:30');
    api.editCoupon.mockReturnValueOnce(throwError(()=>({status:409,error:{detail:'Refresh terms'}})));
    await c.save();
    expect(c.dialogError()).toBe('Refresh terms');
    expect(dialog.close).not.toHaveBeenCalled();
    c.form.patchValue({totalLimit:'20'});
    await c.save();
    expect(api.editCoupon).toHaveBeenCalledWith('a',{version:4,terms:{kind:'FLAT',amount:'25.00',nights:2,
      startsAt:'2027-01-01T00:00:00.000Z',totalLimit:20}});
    expect(dialog.close).toHaveBeenCalled();
  });

  it('confirms each status change at the current version',async()=>{
    const {api,c}=await setup();
    c.open(row,true);
    await c.save();
    expect(api.deactivateCoupon).toHaveBeenCalledWith('a',{version:4});
    c.open({...row,active:false,version:5},true);
    await c.save();
    expect(api.activateCoupon).toHaveBeenCalledWith('a',{version:5});
  });
});
