import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, PricingService, RatePreview } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { NightlyRates } from './rates';

describe('Nightly rates',()=>{
  const day='2028-02-29',end='2028-03-01';
  const type={id:'suite',name:'Suite',basePrice:'100.25'};
  const base={date:day,price:type.basePrice,overridden:false};
  const override={...base,price:'120.00',overridden:true};
  const result={version:5,rateVersion:3,basePrice:type.basePrice,nights:[base]};
  function setup(nights=[base]) {
    const api={previewRates:vi.fn().mockReturnValue(of({...result,nights})),
      setRates:vi.fn().mockReturnValue(of(null)),removeRates:vi.fn().mockReturnValue(of(null))};
    const csrf=vi.fn().mockReturnValue(of(null)),expire=vi.fn(),saved=vi.fn(),writing=vi.fn();
    TestBed.configureTestingModule({providers:[{provide:PricingService,useValue:api},
      {provide:AuthService,useValue:{csrf}},{provide:GuestAccess,useValue:{expire}}]});
    const f=TestBed.createComponent(NightlyRates);
    f.componentRef.setInput('selection',{type,night:nights[0]});
    f.componentRef.setInput('data',{today:day,horizonEnd:'2028-08-27',zone:'Asia/Kolkata'});
    const panel=f.componentInstance;
    panel.saved.subscribe(saved);
    panel.writing.subscribe(writing);
    f.detectChanges();
    return {f,panel,api,csrf,expire,saved,writing};
  }

  it('defaults to one hotel night and saves exact paise once after review',async()=>{
    const {panel,api,csrf,saved,writing}=setup();
    await panel.save();
    panel.price='00045.1';
    await panel.preview(false);
    expect(api.previewRates).toHaveBeenCalledWith('suite',day,end);
    expect(csrf).not.toHaveBeenCalled();
    await Promise.all([panel.save(),panel.save()]);
    expect(csrf).toHaveBeenCalledTimes(1);
    expect(api.setRates).toHaveBeenCalledExactlyOnceWith('suite',day,end,
      {version:5,rateVersion:3,price:'45.10',confirmed:false});
    expect(saved).toHaveBeenCalledWith('Nightly rates saved.');
    expect(writing.mock.calls).toEqual([[true],[false]]);
  });

  it('requires a positive decimal and a nonempty interval inside the horizon',async()=>{
    const {panel,api}=setup();
    for (const price of ['','0','0.00','1.111','12345678901234','-1','1e2']) {
      panel.price=price;
      await panel.preview(false);
      expect(panel.error()).toContain('positive');
    }
    for (const [first,last] of [['',end],['2028-02-28',end],[day,day],[end,day],[day,'2028-08-28']]) {
      panel.start=first;
      panel.end=last;
      await panel.preview(true);
      expect(panel.error()).toContain('180');
    }
    expect(api.previewRates).not.toHaveBeenCalled();
  });

  it('lists mixed sources, cancels without a write and confirms replacements',async()=>{
    const {panel,f,api}=setup([override,{...base,date:end}]);
    panel.end='2028-03-02';
    panel.price='140';
    await panel.preview(false);
    f.detectChanges();
    const section=f.nativeElement.querySelector('section');
    expect(section.textContent).toContain('Override ₹120.00');
    expect(section.textContent).toContain('Base ₹100.25');
    expect(section.textContent).toContain('Confirm replacement');
    section.querySelector('button.link').click();
    await panel.save();
    expect(api.setRates).not.toHaveBeenCalled();
    await panel.preview(false);
    await panel.save();
    expect(api.setRates).toHaveBeenCalledWith('suite',day,'2028-03-02',
      {version:5,rateVersion:3,price:'140.00',confirmed:true});
  });

  it('ignores price on removal, shows current base and confirms with both revisions',async()=>{
    const {panel,f,api}=setup([override]);
    panel.price='';
    await panel.preview(true);
    f.detectChanges();
    expect(f.nativeElement.querySelector('section').textContent).toContain('→ Base ₹100.25');
    await panel.save();
    expect(api.removeRates).toHaveBeenCalledWith('suite',day,end,5,3,true);
  });

  it('skips empty removals and unchanged overrides',async()=>{
    for (const remove of [false,true]) {
      TestBed.resetTestingModule();
      const {panel,csrf}=setup(remove?[base]:[override]);
      await panel.preview(remove);
      expect(panel.changes).toBe(false);
      await panel.save();
      expect(csrf).not.toHaveBeenCalled();
    }
  });

  it('refuses to save a preview without the room type revision',async()=>{
    const {panel,api,csrf}=setup();
    api.previewRates.mockReturnValue(of({...result,rateVersion:undefined}));
    await panel.preview(false);
    await panel.save();
    expect(panel.error()).toContain('Incomplete preview');
    expect(csrf).not.toHaveBeenCalled();
  });

  it('discards pending reviews on selection change',async()=>{
    const {panel,f,api}=setup();
    const late=new Subject<RatePreview>();
    api.previewRates.mockReturnValue(late);
    const pending=panel.preview(false);
    f.componentRef.setInput('selection',{type,night:{...base,date:end}});
    f.detectChanges();
    late.next(result);
    await pending;
    expect(panel.review()).toBeNull();
    expect(panel.start).toBe(end);
    expect(panel.loading()).toBe(false);
  });

  it('requires fresh review after a conflict and handles unavailable and expired sessions',async()=>{
    const {panel,api,expire,saved}=setup();
    api.setRates.mockReturnValue(throwError(()=>({status:409})));
    await panel.preview(false);
    await panel.save();
    expect(panel.error()).toContain('Preview again');
    expect(panel.review()).toBeNull();
    expect(panel.saving()).toBe(false);
    expect(saved).not.toHaveBeenCalled();
    api.previewRates.mockReturnValue(throwError(()=>({status:500})));
    await panel.preview(false);
    expect(panel.error()).toContain('Refresh');
    api.previewRates.mockReturnValue(throwError(()=>({status:403})));
    await panel.preview(false);
    expect(expire).toHaveBeenCalled();
  });
});
