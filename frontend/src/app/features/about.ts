import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { GuestAccess } from '../core/guest-access';
import { BookingGuide } from './booking-guide';

@Component({
  imports: [RouterLink,BookingGuide],
  template: `
    <section class="hero">
      <p class="eyebrow">About StayInn</p>
      <h1>From check-in<br />to check-out.</h1>
      <p>Find a hotel in India that fits your plans, your group and your budget.</p>
      <a routerLink="/">Explore stays <span aria-hidden="true">→</span></a>
    </section>
    <section class="story">
      <img src="/sunlit-boutique.png" alt="" loading="lazy" />
      <div>
        <h2>One booking for the whole group</h2>
        <p>A trip with friends might call for two different rooms. A family holiday might need space for children. StayInn lets you choose each room separately and see one total for the entire stay.</p>
        <p>Start with your destination and dates. Compare the location, facilities and hotel policies, then check how the price changes from night to night.</p>
      </div>
    </section>
    <booking-guide />
    <section class="story">
      <div>
        <h2>For hotel owners</h2>
        <p>Apply for a Partner account to bring your hotel to StayInn. Once approved, submit your property with its rooms, photos and amenities for a separate review.</p>
        <p>Manage your rates, calendar and front desk from your Partner workspace.</p>
        @if(!access.signedIn()){<a routerLink="/register/partner">Start a partner application →</a>}
      </div>
      <img src="/home-stay.jpg" alt="" loading="lazy" />
    </section>
  `,
  styles: `
    :host { display:block; min-width:0; }
    .hero { height:auto; min-height:26rem; }
    .story { display:grid; grid-template-columns:1fr 1fr; align-items:center; gap:clamp(1.5rem,5vw,5rem); margin:3rem auto; max-width:72rem; }
    img { border-radius:1.25rem; width:100%; aspect-ratio:1.45; object-fit:cover; }
    h2 { font:800 clamp(1.6rem,3vw,2.5rem)/1.2 var(--heading); letter-spacing:-.035em; }
    .story p { color:var(--muted); line-height:1.75; margin-top:1rem; }
    .story a { display:inline-block; color:var(--action); font-weight:650; margin-top:1rem; }
    @media(max-width:760px) { .story { grid-template-columns:1fr; } .story img { grid-row:1; } }
  `,
})
export default class About {
  protected access = inject(GuestAccess);
}
