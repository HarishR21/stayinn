import { Component } from '@angular/core';
import { MatTabsModule } from '@angular/material/tabs';

@Component({
  imports:[MatTabsModule],
  styleUrls:['../auth/auth.css','../auth/accounts.css'],
  template:`
    <section class="directory">
      <h1>Catalogs</h1>
      <p class="lead">Manage destinations and amenities for hotel listings.</p>
      <mat-tab-group animationDuration="0ms" mat-stretch-tabs="false" [preserveContent]="true">
      </mat-tab-group>
    </section>`
})
export default class Catalogs {}
