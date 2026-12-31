import { Component, DestroyRef, Injectable, inject, input, signal } from '@angular/core';
import { Listing } from '../../api';

@Injectable()
export class Photos {
  private uploads=new Map<string,File>();
  constructor() {
    inject(DestroyRef).onDestroy(()=>this.uploads.forEach((_,key)=>URL.revokeObjectURL(key)));
  }

  add(file:File) {
    const key=URL.createObjectURL(file);
    this.uploads.set(key,file);
    return key;
  }

  remove(key:string) {
    if (this.uploads.delete(key)) URL.revokeObjectURL(key);
  }

  src(key:string) { return this.uploads.has(key) ? key : '/api/v1/images/'+key; }

  gallery(keys:string[],files:File[]=[]) {
    const images=keys.map(key=>{
      const file=this.uploads.get(key);
      return file ? 'upload:'+(files.push(file)-1) : key;
    });
    return {images,files};
  }

  prepare(value:Listing) {
    const files:File[]=[];
    const refs=(keys:string[])=>this.gallery(keys,files).images;
    const listing={...value,images:refs(value.images),
      types:value.types.map(type=>({...type,images:refs(type.images)}))};
    return {files,listing};
  }
}

@Component({
  selector:'hotel-photos',
  styleUrls:['../auth/auth.css','../auth/accounts.css','./hotel.css'],
  styles: `
    input[type=file] { background:var(--wash); border:1px dashed #6684a7; padding:1rem; }
    input::file-selector-button { color:var(--action); font-weight:650; margin-right:.6rem; cursor:pointer; }
    .gallery { display:grid; grid-template-columns:repeat(auto-fill,minmax(min(100%,12rem),1fr)); }
    figure { border:1px solid var(--line); border-radius:.9rem; padding:.45rem; }
    .gallery img { width:100%; height:9rem; object-fit:cover; }
    figure strong { color:var(--action); padding:.45rem; }
    .link { font-size:.9rem; min-height:44px; }
  `,
  template:`
    <label>{{hotel() ? 'Hotel photos' : 'Room photos (optional)'}}
      <input type="file" multiple accept="image/jpeg,image/png,image/webp" #picker
        (change)="choose(picker)" [disabled]="items().length>=limit()" />
    </label>
    <small>{{hotel() ? '1–10 photos. The first photo is the cover.' : 'Up to 5 photos.'}}
      JPEG, PNG or WebP · 5 MB each · up to 4096 × 4096 px</small>
    @if (error()) { <p role="alert" class="error">{{error()}}</p> }
    <small aria-live="polite">{{items().length}} of {{limit()}} photos selected</small>
    <div class="gallery">
      @for (key of items(); track key; let i=$index) {
        <figure>
          <img [src]="photos.src(key)" [alt]="'Photo '+(i+1)" />
          @if (hotel() && !i) { <strong>Cover</strong> }
          @if (i) { <button type="button" class="link" (click)="move(i)">{{hotel() ? 'Set cover' : 'Move first'}}</button> }
          <button type="button" class="link" (click)="remove(i)">Remove</button>
        </figure>
      }
    </div>`
})
export class PhotoPicker {
  readonly photos=inject(Photos);
  readonly items=input.required<string[]>();
  readonly hotel=input(false);
  readonly error=signal('');
  limit() { return this.hotel()?10:5; }

  choose(picker:HTMLInputElement) {
    const files=Array.from(picker.files ?? []);
    picker.value='';
    this.error.set('');
    if (files.length+this.items().length>this.limit()) return this.error.set('Too many photos. Remove one or select fewer.');
    if (files.some(file=>!file.size || file.size>5242880 || !['image/jpeg','image/png','image/webp'].includes(file.type)))
      return this.error.set('Select JPEG, PNG or WebP files up to 5 MB each.');
    for (const file of files) this.items().push(this.photos.add(file));
  }

  move(index:number) { this.items().unshift(...this.items().splice(index,1)); }
  remove(index:number) { this.photos.remove(this.items().splice(index,1)[0]); this.error.set(''); }
}
