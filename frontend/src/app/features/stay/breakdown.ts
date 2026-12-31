import { Rupees, StayDate } from '../guest-display';
import { Component, input } from '@angular/core';
import { RoomOption } from '../../api';

@Component({
  imports:[Rupees, StayDate],
  selector:'night-breakdown',
  styles:[`
    summary { cursor:pointer; font-weight:650; color:#0054ac; margin:.8rem 0; }
    dl { display:grid; grid-template-columns:1fr auto; gap:.35rem; font-size:.9rem; }
    dd { text-align:right; overflow-wrap:anywhere; }
    h4 { margin:.65rem 0; font-weight:700; }
    section { padding:.6rem 0; border-top:1px solid #dce5f1; }
  `],
  template:`
    <details>
      <summary>Nightly breakdown</summary>
      @for(n of room().nights; track n.date){
        <section>
          <h4>{{n.date | stayDate}}</h4>
          <dl>
            <dt>Standard rate</dt><dd>{{n.base | rupees}}</dd>
            @if(n.override){<dt>Rate for this date</dt><dd>{{n.override | rupees}}</dd>}
            @if(n.weekend!=='0.00'){<dt>Weekend +20%</dt><dd>+{{n.weekend | rupees}}</dd>}
            @if(n.surcharge!=='0.00'){<dt>High demand +15%</dt><dd>+{{n.surcharge | rupees}}</dd>}
            @if(n.reduction!=='0.00'){<dt>Last-minute discount −10%</dt><dd>−{{n.reduction | rupees}}</dd>}
            <dt>Subtotal</dt><dd>{{n.subtotal | rupees}}</dd>
            @if(n.discount!=='0.00'){<dt>Discount</dt><dd>−{{n.discount | rupees}}</dd>}
            <dt>Price before GST</dt><dd>{{n.net | rupees}}</dd>
            <dt>GST {{n.gstPercent}}%</dt><dd>{{n.gst | rupees}}</dd>
            <dt>Total</dt><dd><strong>{{n.total | rupees}}</strong></dd>
          </dl>
        </section>
      }
    </details>
  `
})
export class Breakdown { room=input.required<RoomOption>(); }
