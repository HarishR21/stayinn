import { Component, input } from '@angular/core';
import { RoomOption } from '../../api';

@Component({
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
          <h4>{{n.date}}</h4>
          <dl>
            <dt>Base price</dt><dd>₹{{n.base}}</dd>
            @if(n.override){<dt>Override replaces base</dt><dd>₹{{n.override}}</dd>}
            @if(n.weekend!=='0.00'){<dt>Weekend +20%</dt><dd>+₹{{n.weekend}}</dd>}
            @if(n.surcharge!=='0.00'){<dt>High occupancy +15%</dt><dd>+₹{{n.surcharge}}</dd>}
            @if(n.reduction!=='0.00'){<dt>Last minute −10%</dt><dd>−₹{{n.reduction}}</dd>}
            <dt>Subtotal</dt><dd>₹{{n.subtotal}}</dd>
            @if(n.discount!=='0.00'){<dt>Discount</dt><dd>−₹{{n.discount}}</dd>}
            <dt>Taxable amount</dt><dd>₹{{n.net}}</dd>
            <dt>GST {{n.gstPercent}}%</dt><dd>₹{{n.gst}}</dd>
            <dt>Total</dt><dd><strong>₹{{n.total}}</strong></dd>
          </dl>
        </section>
      }
    </details>
  `
})
export class Breakdown { room=input.required<RoomOption>(); }
