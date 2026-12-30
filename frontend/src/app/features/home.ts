import { Component } from '@angular/core';
import { SearchBox } from './search/search-box';

@Component({
  imports: [SearchBox],
  styles: [':host { min-width:0 } .hero { height:auto } stay-search { width:100% }'],
  template: `
    <section class="hero">
      <p class="eyebrow">Stays across India</p>
      <h1>Find your place.<br />Feel at home.</h1>
      <p>Compare available rooms and full stay prices including GST.</p>
      <stay-search />
    </section>
  `,
})
export default class Home {}
