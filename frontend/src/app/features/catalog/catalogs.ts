import { Component } from '@angular/core';
import { Cities } from './cities';
import { Amenities } from './amenities';
import { MatTabsModule } from '@angular/material/tabs';

@Component({
  imports:[MatTabsModule,Cities,Amenities],
  styleUrls:['../auth/auth.css','../auth/accounts.css'],
  template:`
    <section class="directory">
      <h1>Cities & amenities</h1>
      <p class="lead">Manage destinations and amenities for hotel listings.</p>
      <mat-tab-group class="bg-white rounded-2xl border border-slate-200 p-3" animationDuration="0ms" mat-stretch-tabs="false" [preserveContent]="true">
        <mat-tab label="Cities"><city-catalog /></mat-tab>
        <mat-tab label="Amenities"><ng-template matTabContent><amenity-catalog /></ng-template></mat-tab>
      </mat-tab-group>
    </section>`
})
export default class Catalogs {}
