import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { FrontDeskService, HotelsService } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import Desk from './desk';

describe('Partner front desk',()=>{
  const row={bookingId:'stay',version:2,reference:'STY-TEST',eligible:true,guest:'Guest One',due:'6500.00'};
  const choice={commitmentId:'a',adults:1,children:0,suggested:'101',options:[{id:'101',number:'101'}]};
  async function setup(){
    const params=new BehaviorSubject(convertToParamMap({id:'hotel'}));
    const api={
      frontDesk:vi.fn().mockReturnValue(of({hotel:{name:'Bay',zone:'Asia/Kolkata'},now:'2026-12-30T09:00:00Z',
        counts:{ARRIVALS:1},items:[row]})),
      roomOptions:vi.fn().mockReturnValue(of([choice])),
      checkIn:vi.fn().mockReturnValue(of({receiptId:'receipt'})),
      deskPayment:vi.fn().mockReturnValue(of({receiptId:'debt'})),
    };
    TestBed.configureTestingModule({providers:[provideRouter([]),{provide:ActivatedRoute,useValue:{paramMap:params}},
      {provide:FrontDeskService,useValue:api},{provide:HotelsService,useValue:{}},{provide:GuestAccess,useValue:{}}]});
    const fixture=TestBed.createComponent(Desk);
    await fixture.whenStable();
    fixture.detectChanges();
    const view=fixture.componentInstance;
    const dialog=fixture.nativeElement.querySelector('dialog');
    dialog.showModal=vi.fn();
    dialog.close=vi.fn();
    return {api,params,fixture,view,dialog};
  }

  it('filters queues, changes pages and clears hotel-specific results on switch',async()=>{
    const {fixture,view,api,params}=await setup();
    expect(fixture.nativeElement.textContent).toContain('Guest One');
    await view.load('DEPARTURES',1,' Lee ');
    expect(api.frontDesk).toHaveBeenLastCalledWith('hotel','DEPARTURES','Lee',1);
    params.next(convertToParamMap({id:'second'}));
    expect(api.frontDesk).toHaveBeenLastCalledWith('second','ARRIVALS','',0);
    api.frontDesk.mockReturnValue(throwError(()=>({status:404})));
    await view.load();
    expect(view.error()).toContain('Unable');
  });

  it('refreshes alternatives and requires full consent for the new balance',async()=>{
    const {view,api,dialog,fixture}=await setup();
    view.open(row,dialog);
    await fixture.whenStable();
    await view.options(row,0,'101');
    fixture.detectChanges();
    expect(dialog.textContent).toContain('6500.00');
    expect(api.roomOptions).toHaveBeenLastCalledWith('stay','hotel',['101']);
    await view.confirm(row,dialog);
    expect(api.checkIn).not.toHaveBeenCalled();
    view.received=true;
    view.tender='UPI';
    view.names['a']='Anu\nSam';
    await view.confirm(row,dialog);
    expect(api.checkIn).not.toHaveBeenCalled();
    view.names['a']=' Anu ';
    await view.confirm(row,dialog);
    expect(api.checkIn).toHaveBeenCalledWith('stay','hotel',{version:2,
      assignments:[{commitmentId:'a',roomId:'101',occupants:['Anu']}],payment:{method:'UPI',amount:'6500.00'}});
    expect(view.message()).toContain('receipt');
  });

  it('avoids recollecting prepaid stays and refreshes after an uncertain result',async()=>{
    const {view,api,dialog}=await setup();
    await view.options(row);
    api.checkIn.mockReturnValue(throwError(()=>({status:409})));
    await view.confirm({...row,due:'0.00'},dialog);
    expect(api.checkIn.mock.calls[0][2].payment).toBeUndefined();
    expect(view.message()).toContain('before collecting again');
    expect(api.frontDesk).toHaveBeenCalledTimes(2);
  });

  it('shows settled, pending and failed no-show outcomes without offering repeat payment',async()=>{
    const {view,api,fixture}=await setup();
    const stay={...row,state:'NO_SHOW',eligible:false,retainedCharge:'5600.00',due:'0.00'};
    const online={...stay,method:'ONLINE',noShowRefund:'11200.00',noShowRefunded:'5600.00'};
    api.frontDesk.mockReturnValue(of({hotel:{zone:'Asia/Kolkata'},now:'2026-12-30T18:31:00Z',
      counts:{NO_SHOWS:4},items:[{...stay,method:'PAY_AT_HOTEL'},
        {...online,bookingId:'two'},{...online,bookingId:'three',refundFailed:true},
        {...stay,bookingId:'four',method:'PAY_AT_HOTEL',due:'5600.00'}]}));
    await view.load('NO_SHOWS',0,'guest');
    fixture.detectChanges();
    expect(api.frontDesk).toHaveBeenLastCalledWith('hotel','NO_SHOWS','guest',0);
    const text=fixture.nativeElement.textContent;
    expect(text).toContain('Paid at desk');
    expect(text).toContain('Refund pending');
    expect(text).toContain('Refunded ₹5600.00 of ₹11200.00');
    expect(text).toContain('Refund needs attention');
    expect(text.match(/Record payment/g)).toHaveLength(1);
  });

  it('hides the stay total after the cutoff while the sweep is pending',async()=>{
    const {view,api,fixture}=await setup();
    api.frontDesk.mockReturnValue(of({hotel:{zone:'Asia/Kolkata'},now:'2026-12-30T18:29:00Z',
      counts:{ARRIVALS:1},items:[{...row,eligible:false,awaitingSweep:true}]}));
    await view.load();
    fixture.detectChanges();
    const el=fixture.nativeElement.querySelector('.stay');
    expect(el.textContent).toContain('Settlement pending');
    expect(el.textContent).not.toContain('6500.00');
    expect(el.querySelector('button')).toBeNull();
  });

  it('blocks unsafe options and collects retained debts separately',async()=>{
    const {view,api,dialog}=await setup();
    api.roomOptions.mockReturnValue(throwError(()=>({status:409})));
    await view.options(row);
    expect(view.problem()).toContain('No safe assignment');
    const debt={...row,eligible:false,state:'CANCELLED'};
    view.open(debt,dialog);
    view.received=true;
    await view.confirm(debt,dialog);
    expect(api.deskPayment).toHaveBeenCalledOnce();
    expect(api.checkIn).not.toHaveBeenCalled();
  });
});
