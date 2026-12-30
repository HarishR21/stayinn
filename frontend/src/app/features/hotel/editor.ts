import { Component, HostListener, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { Amenity, AuthService, CatalogService, HotelsService, Listing } from '../../api';
import { GuestAccess } from '../../core/guest-access';
import { Options } from './fields';
import { Photos, PhotoPicker } from './photos';
import { Switcher } from './switcher';

@Component({
  imports:[RouterLink,FormsModule,MatButton,Switcher,Options,PhotoPicker],
  providers:[Photos],
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css'],
  template:`
    <section class="directory">
      <a class="link" [routerLink]="['/partner/hotels',id]">Back to hotel</a>
      <hotel-switcher [current]="id"/>
      @if (value(); as row) {
        <h1>Edit {{row.name}}</h1>
        <p class="lead">{{suspended ? 'This hotel stays suspended after saving.' : 'Saved changes take effect immediately.'}}
          Contact details, location, identity and room photos are locked here.</p>
        <fieldset class="panel" [disabled]="busy()">
          <label>Hotel description<textarea rows="5" maxlength="3000" required [(ngModel)]="row.description"></textarea></label>
          <amenity-options [options]="options" [selected]="row.amenities"/>
          <hotel-photos [items]="row.images" [hotel]="true"/>
          <p>Keep at least one hotel photo. Removed photos become unavailable when you save.</p>
          <div class="actions mt-4">
            <button matButton="filled" [disabled]="busy() || !dirty()" (click)="save()">{{busy()?'Saving…':'Save changes'}}</button>
            <a class="link" [routerLink]="['/partner/hotels',id]">Cancel</a>
          </div>
        </fieldset>
      } @else if (busy()) { <p role="status">Loading hotel…</p> }
      @if (error()) {
        <p class="error" role="alert">{{error()}}</p>
        <button class="link" (click)="reload()">Reload hotel</button>
      }
    </section>`
})
export default class Editor {
  private api=inject(HotelsService);
  private catalog=inject(CatalogService);
  private auth=inject(AuthService);
  private access=inject(GuestAccess);
  private photos=inject(Photos);
  private router=inject(Router);
  private route=inject(ActivatedRoute);
  readonly value=signal<Listing|null>(null);
  readonly busy=signal(false);
  readonly error=signal('');
  options:Amenity[]=[];
  id=this.route.snapshot.paramMap.get('id')!;
  suspended=false;
  private version=0;
  private original='';
  private revision=0;

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed()).subscribe(params=>{
      this.id=params.get('id') ?? this.id;
      void this.load();
    });
  }

  private snapshot(row:Listing) { return JSON.stringify([row.description,row.amenities,row.images]); }
  dirty() {
    const row=this.value();
    return !!row && this.snapshot(row)!==this.original;
  }
  canLeave() {
    return !this.dirty() || (!this.busy() && window.confirm('Discard unsaved hotel changes?'));
  }
  @HostListener('window:beforeunload',['$event'])
  unload(event:BeforeUnloadEvent) { if (this.dirty()) event.preventDefault(); }

  reload() { if (this.canLeave()) void this.load(); }
  private async load() {
    const revision=++this.revision;
    this.value()?.images.forEach(key=>this.photos.remove(key));
    this.value.set(null);
    this.error.set('');
    this.busy.set(true);
    try {
      const detail=await firstValueFrom(this.api.hotelDetail(this.id));
      if (revision!==this.revision) return;
      const hotel=detail.hotel!;
      if (!['APPROVED','SUSPENDED'].includes(hotel.status!)) return this.error.set('This hotel cannot be edited here.');
      const options:Amenity[]=[];
      for (let page=0;;page++) {
        const result=await firstValueFrom(this.catalog.listAmenities('','','HOTEL',page,50));
        if (revision!==this.revision) return;
        options.push(...result.items??[]);
        if (!result.items?.length || options.length>=(result.totalElements??0)) break;
      }
      this.options=options;
      this.version=hotel.version!;
      this.suspended=hotel.status==='SUSPENDED';
      this.original=this.snapshot(detail.listing!);
      this.value.set(detail.listing!);
    } catch (e) { if (revision===this.revision) this.fail(e); }
    finally { if (revision===this.revision) this.busy.set(false); }
  }

  async save() {
    const row=this.value();
    if (!row || this.busy() || !this.dirty()) return;
    if (!row.description.trim()) return this.error.set('Enter a description.');
    if (!row.images.length) return this.error.set('Keep at least one hotel photo.');
    this.busy.set(true);
    this.error.set('');
    try {
      const {files,listing}=this.photos.prepare(row);
      const metadata={version:this.version,description:listing.description.trim(),amenities:listing.amenities,images:listing.images};
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(this.api.editHotel(this.id,metadata,files));
      this.original=this.snapshot(row);
      await this.router.navigate(['/partner/hotels',this.id]);
    } catch (e) { this.fail(e); }
    finally { this.busy.set(false); }
  }

  private fail(e:any) {
    if (e.status===401 || e.status===403) {
      this.value.set(null);
      this.access.expire();
    } else this.error.set(e.status===409?'Hotel or amenities changed. Reload before saving.':
      e.error?.detail ?? 'Unable to complete the request. Please try again.');
  }
}
