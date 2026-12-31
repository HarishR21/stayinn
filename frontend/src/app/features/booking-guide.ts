import { Component } from '@angular/core';

@Component({
  selector: 'booking-guide',
  template: `
    <section class="benefits">
      <h2>Why book with StayInn?</h2>
      <ol>
        <li><strong>01 &nbsp; Compare rooms</strong>See which rooms fit your group, with photos, amenities and reviews from past guests.</li>
        <li><strong>02 &nbsp; Review the full price</strong>Check each night’s rate, any coupon discount and GST before you confirm.</li>
        <li><strong>03 &nbsp; Manage your stay</strong>Open My Trips for your booking reference, payment status and available changes.</li>
      </ol>
    </section>
    <section class="faq">
      <div><h2>Before you book</h2><p>Frequently asked questions</p></div>
      <div>
        @for(item of questions; track item[0]){
          <details><summary>{{item[0]}}</summary><p>{{item[1]}}</p></details>
        }
      </div>
    </section>
  `,
  styles: `
    :host { display:grid; gap:clamp(2rem,5vw,4rem); margin-block:clamp(2rem,5vw,4rem); }
    h2 { font:800 clamp(1.45rem,2.3vw,2rem)/1.2 var(--heading); letter-spacing:-.035em; }
    .benefits { background:var(--ink); color:white; padding:clamp(1.5rem,4vw,3.5rem); border-radius:1.25rem; }
    ol,.faq { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:2rem; }
    ol { color:#dceaff; margin-top:1.75rem; line-height:1.7; }
    strong { display:block; margin-bottom:.4rem; color:white; font-size:1.08rem; }
    .faq { grid-template-columns:1fr 2fr; }
    details { border-bottom:1px solid var(--line); padding:.9rem .25rem; }
    details:first-child { border-top:1px solid var(--line); }
    summary { font-weight:650; padding:.35rem 0; }
    summary::marker { color:var(--action); }
    p { color:var(--muted); line-height:1.7; margin-top:.6rem; max-width:68ch; }
    @media(max-width:760px) { ol,.faq { grid-template-columns:1fr; gap:1.2rem; } }
  `,
})
export class BookingGuide {
  protected questions = [
    ['Can I search without an account?', 'Yes. Choose a city, dates and guests to compare stays. Sign in or create an account when you’re ready to review your booking.'],
    ['Can I book more than one room?', 'You can request up to four rooms in one booking. Add the adults and children staying in each room, then choose a room type for each one.'],
    ['Can I pay at the hotel?', 'For stays of up to three nights you can choose Pay at Hotel or pay online. Longer stays require online payment. If your total is zero, no payment is needed.'],
    ['When is my stay confirmed?', 'Look for Booking confirmed in My Trips. If you choose online payment, you have 10 minutes to finish paying. If you pay at the hotel, you can confirm your stay without paying online.'],
    ['Where can I find my booking?', 'Open My Trips with the account you booked with. Look under Awaiting payment if you still need to pay online.'],
    ['How do I check the cancellation charge?', 'Open the booking in My Trips and review the cancellation amounts before confirming. The hotel’s local time determines the deadline.'],
  ];
}
