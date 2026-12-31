import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';
import { CatalogService } from '../api';
import { GuestAccess } from '../core/guest-access';
import { SearchBox } from './search/search-box';

@Component({
  imports: [SearchBox, RouterLink],
  styleUrl: 'home.css',
  template: `
    <section class="welcome">
      <p>Hotels across India</p>
      <h1>Find your place.<br />Feel at home.</h1>
      <span>Compare rooms and prices with GST included.</span>
    </section>
    <stay-search #search />
    @if (cities()?.items?.length) {
      <section class="destinations" aria-label="Explore destinations">
        <strong>Explore by city</strong>
        @for(city of cities()?.items?.slice(0,6); track city.id) {
          <button (click)="search.select(city); search.submit()">{{city.name}} <span aria-hidden="true">↗</span></button>
        }
      </section>
    }
    <section class="guide">
      <h2>Why book with StayInn?</h2>
      <div class="cards">
        @for (item of highlights; track item.title) {
          <article>
            <img [src]="item.photo" loading="lazy" alt="" />
            <h3>{{item.title}}</h3>
            <p>{{item.copy}}</p>
          </article>
        }
      </div>
    </section>
    @if (!access.signedIn()) {
      <section class="partner">
        <div><h2>Welcome guests to your hotel</h2><p>Create a partner account to list your property and manage bookings.</p></div>
        <a routerLink="/register/partner">Get started <span aria-hidden="true">→</span></a>
      </section>
    }
  `,
})
export default class Home {
  protected access = inject(GuestAccess);
  protected cities = toSignal(inject(CatalogService).listCities('', undefined, 0, 10).pipe(catchError(() => of(null))));
  protected highlights = [
    { photo:'/bright-hotel.png', title:'Choose your room', copy:'Compare room photos, amenities and space for everyone in your group.' },
    { photo:'/sunlit-boutique.png', title:'Know the full price', copy:'See nightly rates, taxes and the total for all your rooms before you book.' },
    { photo:'/coastal-resort.png', title:'Keep your plans together', copy:'Find your booking, check payment details and manage your stay in My Trips.' },
  ];
}
