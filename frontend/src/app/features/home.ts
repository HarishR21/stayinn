import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButton } from '@angular/material/button';

@Component({
  imports: [RouterLink, MatButton],
  template: `
    <section class="hero">
      <p class="eyebrow">Stays across India</p>
      <h1>Find your place.<br />Feel at home.</h1>
      <p>Hotel bookings are coming soon to Chennai, Coimbatore and Bengaluru.</p>
      <a matButton="filled" routerLink="/about">About StayInn <span aria-hidden="true">→</span></a>
    </section>
  `,
})
export default class Home {}
