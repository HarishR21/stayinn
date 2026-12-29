import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  imports: [RouterLink],
  template: `
    <section class="hero">
      <p class="eyebrow">About StayInn</p>
      <h1>From check-in<br />to check-out.</h1>
      <p>We’re building a place to compare hotels across India, see what each night costs with tax, and manage your stay directly with the hotel.</p>
      <a routerLink="/">Back home</a>
    </section>
  `,
})
export default class About {}
