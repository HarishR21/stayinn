import { Pipe, PipeTransform } from '@angular/core';

// Prices arrive as decimal strings. Group digits without converting money to a float.
@Pipe({name:'rupees'})
export class Rupees implements PipeTransform {
  transform(value?:string|null){
    if(!value || !/^-?\d+(\.\d{1,2})?$/.test(value)) return '—';
    const [whole,fraction='']=value.replace('-','').split('.');
    const head=whole.slice(0,-3).replace(/\B(?=(\d{2})+(?!\d))/g,',');
    return (value.startsWith('-')?'−':'')+'₹'+(head?head+',':'')+whole.slice(-3)+'.'+fraction.padEnd(2,'0');
  }
}

const dates=new Intl.DateTimeFormat('en-IN',{day:'numeric',month:'short',year:'numeric',timeZone:'UTC'});
const months=new Intl.DateTimeFormat('en-IN',{month:'long',year:'numeric',timeZone:'UTC'});

@Pipe({name:'stayDate'})
export class StayDate implements PipeTransform {
  transform(value?:string|null){
    if(!value) return '—';
    const month=value.length===7;
    const date=new Date(value+(month?'-01':'')+'T00:00:00Z');
    return Number.isNaN(date.getTime()) ? value : (month?months:dates).format(date);
  }
}

const labels:Record<string,string>={
  PENDING_PAYMENT:'Awaiting payment',CONFIRMED:'Confirmed',CHECKED_IN:'Checked in',
  CHECKED_OUT:'Completed',CANCELLED:'Cancelled',EXPIRED:'Payment window ended',NO_SHOW:'Missed check-in',
  CREATED:'Started',AUTHORIZED:'Authorised',CAPTURED:'Paid',PROCESSED:'Completed',
  FAILED:'Failed',PENDING:'In progress',SUCCESS:'Successful',REFUNDED:'Refunded',
  LATE_PAYMENT:'Payment received after the deadline',DUPLICATE_PAYMENT:'Duplicate payment',
  EARLY_CHECKOUT:'Early check-out',DATES_CHANGED:'Date change',CANCELLATION:'Cancellation'
};

@Pipe({name:'guestStatus'})
export class GuestStatus implements PipeTransform {
  transform(value?:string|null){
    if(!value) return '';
    return labels[value]??value.charAt(0).toUpperCase()+value.slice(1).replaceAll('_',' ').toLowerCase();
  }
}

@Pipe({name:'party'})
export class PartySize implements PipeTransform {
  transform(adults?:number|null,children?:number|null){
    return [adults && adults+(adults===1?' adult':' adults'),children && children+(children===1?' child':' children')]
      .filter(Boolean).join(' · ');
  }
}
