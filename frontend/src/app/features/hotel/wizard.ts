import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButton } from '@angular/material/button';
import { firstValueFrom, Observable } from 'rxjs';
import { Amenity, AuthService, CatalogService, City, HotelsService, Listing } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Options, PropertyFields } from './fields';
import { PhotoPicker, Photos } from './photos';
import { newType, RoomEditor, roomError } from './rooms';
import { RoomDrafts } from './room-draft';
import { Summary } from './summary';

async function allPages<T>(fetch:(page:number)=>Observable<{items?:T[],totalElements?:number}>) {
  const results:T[]=[];
  for (let page=0;;page++) {
    const data=await firstValueFrom(fetch(page));
    results.push(...data.items??[]);
    if (!data.items?.length || results.length>=(data.totalElements??0)) return results;
  }
}

@Component({
  imports:[RouterLink,MatButton,PropertyFields,Options,PhotoPicker,RoomEditor,Summary],
  providers:[Photos],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css','./wizard.css'],
  template:`
    <section class="directory">
      <a routerLink="/partner/hotels" class="link">My hotels</a>
      <h1>{{id?'Correct listing':'Add hotel'}}</h1>
      @if (reason) { <p class="error">{{reason}}</p> }
      @if (!ready()) {
        @if (!error()) { <p role="status">Loading details…</p> }
        @else { <button class="link" (click)="load()">Retry</button> }
      } @else {
        <ol aria-label="Listing progress">
          @for(label of steps; track label; let i=$index){
            <li [class.done]="i<step()" [attr.aria-current]="i===step()?'step':null"><span>{{i+1}}</span>{{label}}</li>
          }
        </ol>
        <p class="lead">Step {{step()+1}} of 4 · {{steps[step()]}} · Changes are saved only on submission.</p>
        <div #section [class.panel]="step()<2" tabindex="-1">
          @switch (step()) {
            @case (0) { <property-fields [value]="value" [cities]="cities"/> }
            @case (1) {
              <h2>Hotel facilities and photos</h2>
              <amenity-options [options]="hotelOptions" [selected]="value.amenities"/>
              <hotel-photos [items]="value.images" [hotel]="true"/>
            }
            @case (2) { <room-editor [drafts]="drafts" [types]="value.types" [options]="roomOptions"/> }
            @case (3) {
              <div class="review">
                <h2>Review your listing</h2>
                <p>{{value.types.length}} {{value.types.length===1?'room type':'room types'}} · {{total()}} {{total()===1?'room':'rooms'}} · {{value.images.length}} hotel {{value.images.length===1?'photo':'photos'}}</p>
                <p>Check room numbers, guest limits and nightly rates. Use Back to make changes before submitting for approval.</p>
              </div>
              <listing-summary [value]="value" [names]="names" [city]="city()"/> }
          }
        </div>
        <div class="actions">
          @if (step()) { <button class="link" [disabled]="busy()" (click)="move(-1,section)">Back</button> }
          @if (step()<3) { <button matButton="filled" (click)="move(1,section)">Continue</button> }
          @else { <button matButton="filled" [disabled]="busy()" (click)="submit()">{{busy()?'Submitting…':id?'Resubmit hotel':'Submit hotel'}}</button> }
        </div>
      }
      @if (error()) { <p role="alert" class="error mt-4">{{error()}}</p> }
    </section>`
})
export default class Wizard {
  private catalog=inject(CatalogService);
  private api=inject(HotelsService);
  private access=inject(GuestAccess);
  private auth=inject(AuthService);
  private router=inject(Router);
  private photos=inject(Photos);
  readonly id=inject(ActivatedRoute).snapshot.paramMap.get('id');
  readonly drafts=new RoomDrafts();
  total() { return this.value.types.reduce((sum,type)=>sum+type.rooms.length,0); }
  readonly requestId=crypto.randomUUID();
  readonly steps=['Property','Facilities and photos','Rooms','Review'];
  readonly ready=signal(false);
  readonly busy=signal(false);
  readonly error=signal('');
  readonly step=signal(0);
  cities:City[]=[];
  hotelOptions:Amenity[]=[];
  roomOptions:Amenity[]=[];
  names:Record<string,string>={};
  version?:number;
  reason?:string;
  value:Listing={name:'',description:'',cityId:'',pin:'',address:'',email:'',phone:'',zone:'Asia/Kolkata',
    amenities:[],images:[],types:[newType()]};

  constructor() { void this.load(); }

  async load() {
    this.error.set('');
    try {
      const [cities,amenities,detail]=await Promise.all([
        allPages<City>(page=>this.catalog.listCities('','ACTIVE',page,50)),
        allPages<Amenity>(page=>this.catalog.listAmenities('','','',page,50)),
        this.id ? firstValueFrom(this.api.hotelDetail(this.id)) : undefined
      ]);
      this.cities=cities;
      this.hotelOptions=amenities.filter(a=>a.scope!=='ROOM_TYPE');
      this.roomOptions=amenities.filter(a=>a.scope!=='HOTEL');
      this.names=Object.fromEntries(amenities.map(a=>[a.id!,a.name!]));
      if (detail) {
        if (detail.hotel?.status!=='REJECTED') return this.error.set('Only rejected hotels can be corrected.');
        this.reason=detail.hotel.reason;
        this.version=detail.hotel.version;
        this.value=detail.listing!;
        if (!this.city()) this.value.cityId='';
      }
      this.ready.set(true);
    } catch (e) { this.fail(e); }
  }

  city() {
    const city=this.cities.find(c=>c.id===this.value.cityId);
    return city ? city.name+', '+city.state : '';
  }

  move(delta:number,section:HTMLElement) {
    this.error.set('');
    if (delta>0) {
      const invalid=section.querySelector<HTMLInputElement>('input:invalid,select:invalid,textarea:invalid');
      if (invalid) { invalid.reportValidity(); return; }
      const row=this.value;
      if (this.step()===0) {
        if (!this.city() || !row.name.trim() || !row.description.trim() || !row.address.trim())
          return this.error.set('Complete the property details and choose an active city.');
        if ((row.latitude==null)!==(row.longitude==null)) return this.error.set('Enter both coordinates or leave both blank.');
      }
      if (this.step()===1 && !row.images.length) return this.error.set('Add at least one hotel photo.');
      if (this.step()===2) {
        const incomplete=row.types.findIndex(type=>this.drafts.get(type).pending || !type.rooms.length);
        if (incomplete>=0) {
          const draft=this.drafts.get(row.types[incomplete]);
          draft.error=draft.pending ? 'Choose Add rooms or Clear entry before continuing.' : 'Add at least one room number for this type.';
          section.querySelectorAll<HTMLElement>('room-editor .inventory .add')[incomplete]?.focus();
          return;
        }
        const message=roomError(row.types);
        if (message) return this.error.set(message);
      }
    }
    this.step.update(step=>step+delta);
    section.focus();
  }

  async submit() {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      const {listing,files}=this.photos.prepare(this.value);
      const metadata={listing,version:this.version,requestId:this.requestId};
      await firstValueFrom(this.auth.csrf());
      const receipt=await firstValueFrom(this.id ? this.api.resubmitHotel(this.id,metadata,files) : this.api.submitHotel(metadata,files));
      await this.router.navigate(['/partner/hotels',receipt.hotelId]);
    } catch (e) { this.fail(e); }
    finally { this.busy.set(false); }
  }

  private fail(e:any) {
    if (e.status===401 || e.status===403) this.access.expire();
    else if (e.status===409) this.error.set('The listing or catalog has changed. Check My hotels before trying again.');
    else this.error.set(e.error?.detail ?? 'Unable to complete this request. Please try again.');
  }
}
