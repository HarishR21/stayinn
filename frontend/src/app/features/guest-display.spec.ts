import { GuestStatus, PartySize, Rupees, StayDate } from './guest-display';

describe('Guest language',()=>{
  it('keeps every paise when grouping Indian currency',()=>{
    const money=new Rupees();
    expect(money.transform('0.00')).toBe('₹0.00');
    expect(money.transform('123.5')).toBe('₹123.50');
    expect(money.transform('1200.01')).toBe('₹1,200.01');
    expect(money.transform('1234567890123.99')).toBe('₹12,34,56,78,90,123.99');
    expect(money.transform(undefined)).toBe('—');
  });

  it('keeps calendar dates intact and distinguishes booking and payment states',()=>{
    const date=new StayDate(),status=new GuestStatus(),party=new PartySize();
    expect(date.transform('2028-02-29')).toBe('29 Feb 2028');
    expect(date.transform('2026-12')).toBe('December 2026');
    expect(status.transform('PENDING_PAYMENT')).toBe('Awaiting payment');
    expect(status.transform('CHECKED_OUT')).toBe('Completed');
    expect(status.transform('EXPIRED')).toBe('Payment window ended');
    expect(status.transform('CAPTURED')).toBe('Paid');
    expect(status.transform('UNDER_REVIEW')).toBe('Under review');
    expect(party.transform(1,1)).toBe('1 adult · 1 child');
    expect(party.transform(2,0)).toBe('2 adults');
    expect(party.transform(0,2)).toBe('2 children');
  });
});
