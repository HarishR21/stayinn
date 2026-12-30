import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { FrontDeskService } from '../../api';
import { Departure } from './departure';

describe('Departure',()=>{
  const stay={bookingId:'b',reference:'STY-TEST',numbers:'101, 102',guest:'Arrival Guest',overdue:true};
  const plan={previewId:'preview',zone:'Asia/Kolkata',scheduledDeparture:'2027-01-15',
    checkedInAt:'2027-01-10T06:30:00Z',expiresAt:'2027-01-12T05:35:00Z',
    unusedNights:[{date:'2027-01-14',net:'1000.00',gst:'120.00',total:'1120.00'}],
    refundable:'1120.00',method:'PAY_AT_HOTEL'};

  async function setup(data=plan) {
    const api={checkOutPreview:vi.fn().mockReturnValue(of(data)),
      checkOut:vi.fn().mockReturnValue(of({releasedNights:data.unusedNights.length,refund:data.refundable}))};
    TestBed.configureTestingModule({providers:[{provide:FrontDeskService,useValue:api}]});
    const fixture=TestBed.createComponent(Departure);
    const view=fixture.componentInstance;
    const finished=vi.fn();
    view.finished.subscribe(finished);
    fixture.detectChanges();
    const dialog=fixture.nativeElement.querySelector('dialog');
    dialog.showModal=vi.fn();
    dialog.close=vi.fn();
    await view.open('hotel',stay);
    fixture.detectChanges();
    return {view,api,dialog,finished};
  }

  it('requires explicit consent and acknowledgement of the exact manual refund',async()=>{
    const {view,api,dialog,finished}=await setup();
    expect(dialog.textContent).toContain('₹1000.00 + ₹120.00 GST');
    expect(dialog.textContent).toContain('Overdue');
    await view.confirm();
    view.choice=true;
    await view.confirm();
    expect(api.checkOut).not.toHaveBeenCalled();
    view.tender='UPI';
    view.reference='  ABC  ';
    view.returned=true;
    await view.confirm();
    expect(api.checkOut).toHaveBeenCalledWith('b','hotel',{previewId:'preview',refundUnused:true,
      manualRefund:{method:'UPI',reference:'ABC',amount:'1120.00'}});
    expect(finished).toHaveBeenCalledWith(expect.stringContaining('Desk refund recorded'));
  });

  it('sends no desk payment for online refunds',async()=>{
    const {view,api,finished}=await setup({...plan,method:'ONLINE'});
    view.choice=true;
    await view.confirm();
    expect(api.checkOut.mock.calls[0][2].manualRefund).toBeUndefined();
    expect(finished).toHaveBeenCalledWith(expect.stringContaining('Refund requested'));
  });

  it('skips the choice for normal checkout',async()=>{
    const {view,dialog,finished}=await setup({...plan,refundable:'0.00',unusedNights:[]});
    expect(dialog.querySelector('input')).toBeNull();
    await view.confirm();
    expect(finished).toHaveBeenCalledWith(expect.stringContaining('No refund'));
  });

  it('requires a new review after stale consent and disables unavailable previews',async()=>{
    const {view,api,finished}=await setup();
    api.checkOut.mockReturnValue(throwError(()=>({error:{code:'PREVIEW_STALE'}})));
    view.choice=false;
    await view.confirm();
    expect(finished).toHaveBeenCalledWith(expect.stringContaining('preview expired'));
    api.checkOutPreview.mockReturnValue(throwError(()=>({status:404})));
    await view.open('hotel',stay);
    expect(view.choice).toBeNull();
    expect(view.error()).toContain('unavailable');
    await view.confirm();
    expect(api.checkOut).toHaveBeenCalledTimes(1);
  });
});
