import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, CommissionService, HotelCommission } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Commission } from './commission';

describe('Hotel commission',()=>{
  const initial={rate:'15.00',version:0,history:[]};
  const changed={rate:'12.75',version:1,history:[{version:1,actorName:'Admin One',
    occurredAt:'2026-12-30T12:00:00Z',previousRate:'15.00',newRate:'12.75'}]};
  const fail=(status:number)=>throwError(()=>({status}));

  async function setup(first=of<HotelCommission>(initial)){
    const getCommission=vi.fn().mockReturnValueOnce(first).mockReturnValue(of(changed));
    const updateCommission=vi.fn().mockReturnValue(of(changed));
    const csrf=vi.fn(()=>of({})),expire=vi.fn();
    TestBed.configureTestingModule({providers:[
      {provide:CommissionService,useValue:{getCommission,updateCommission}},
      {provide:AuthService,useValue:{csrf}},{provide:GuestAccess,useValue:{expire}}]});
    const f=TestBed.createComponent(Commission);
    f.componentRef.setInput('hotelId','bay');
    f.detectChanges();
    await f.whenStable();
    f.detectChanges();
    return {f,c:f.componentInstance,getCommission,updateCommission,csrf,expire};
  }

  it('validates decimal rates, suppresses no-ops and shows the saved history',async()=>{
    const {c,f,getCommission,updateCommission,csrf}=await setup();
    expect(getCommission).toHaveBeenCalledWith('bay');
    expect(f.nativeElement.textContent).toContain('No commission changes yet');
    for(const value of ['','15','15.0','-1','1.999','100.01','101','1e1','NaN']){
      c.rate=value;
      expect(c.canSave()).toBe(false);
      await c.save();
    }
    expect(csrf).not.toHaveBeenCalled();
    for(const value of ['0','0.01','99.99','100','100.00','12.75']){
      c.rate=value;
      expect(c.canSave()).toBe(true);
    }
    await Promise.all([c.save(),c.save()]);
    expect(csrf).toHaveBeenCalledTimes(1);
    expect(updateCommission).toHaveBeenCalledWith('bay',{version:0,rate:'12.75'});
    expect(c.canSave()).toBe(false);
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('15.00% → 12.75%');
    expect(f.nativeElement.textContent).toContain('Admin One');
    expect(f.nativeElement.textContent).toContain('UTC');
  });

  it('keeps a failed draft and requires a reload after a stale edit',async()=>{
    const {c,updateCommission}=await setup();
    updateCommission.mockReturnValueOnce(fail(503)).mockReturnValueOnce(fail(409));
    c.rate='20';
    await c.save();
    expect(c.rate).toBe('20');
    expect(c.error()).toContain('Could not save');
    await c.save();
    expect(c.error()).toContain('Reload');
    await c.save();
    expect(updateCommission).toHaveBeenCalledTimes(2);
    await c.load();
    expect(c.rate).toBe('12.75');
    expect(c.stale()).toBe(false);
    expect(c.error()).toBe('');
  });

  it('rejects incomplete settings and expires denied sessions',async()=>{
    const {c,getCommission,expire}=await setup(of({rate:'10.00'}));
    expect(c.current()).toBeNull();
    expect(c.error()).toContain('Unable to load');
    getCommission.mockReturnValueOnce(fail(403));
    await c.load();
    expect(expire).toHaveBeenCalled();
    await c.load();
    expect(c.current()).toEqual(changed);
  });

  it('blocks editing while waiting for the server',async()=>{
    const pending=new Subject<HotelCommission>();
    const {c,getCommission}=await setup(pending.asObservable());
    await c.load();
    expect(getCommission).toHaveBeenCalledTimes(1);
    expect(c.busy()).toBe(true);
    pending.next(initial);
    await Promise.resolve();
    expect(c.busy()).toBe(false);
  });
});
