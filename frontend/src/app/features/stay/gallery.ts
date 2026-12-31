import { Component, computed, input, signal } from '@angular/core';
import { GalleryImage } from '../../api';

@Component({
  selector:'stay-gallery',
  styles:[`
    :host { display:block; min-width:0; }
    button { cursor:pointer; border-radius:.8rem; overflow:hidden; }
    button:focus-visible { outline:3px solid #036ee4; outline-offset:2px; }
    img { object-fit:cover; width:100%; height:100%; }
    .photo { width:100%; display:block; height:clamp(15rem,35vw,32rem); position:relative; }
    .photo span { position:absolute; bottom:1rem; right:1rem; color:white; background:#09224ee0; padding:.5rem 1rem; border-radius:2rem; }
    .compact { height:15rem; }
    .photo { background:var(--wash); }
    .fallback { background:var(--wash); color:var(--muted); border-radius:1rem; padding:4rem 1rem; text-align:center; }
    .rail button { width:7.5rem; height:5rem; flex-shrink:0; }
    .rail { display:flex; gap:.6rem; overflow:auto; padding:.5rem .25rem; }
    [aria-pressed=true] { outline:3px solid #036ee4; }
    dialog { margin:auto; background:#081d3d; color:white; border-radius:1rem; padding:1rem; width:min(94vw,65rem); }
    dialog::backdrop { background:#061830d9; }
    dialog img { max-height:70dvh; object-fit:contain; }
    dialog button { padding:.65rem; background:#183865; }
    footer { display:flex; align-items:center; justify-content:space-between; gap:.25rem; flex-wrap:wrap; margin-top:.8rem; }
  `],
  template:`
    @if(current(); as photo) {
      <button class="photo" [class.compact]="compact()" (click)="viewer.showModal()" [attr.aria-label]="'Enlarge '+label()+' photo'">
        <img [src]="src(photo)" [alt]="label()" (error)="failed.set(src(photo))" [hidden]="failed()===src(photo)"/>
        @if(failed()===src(photo)){ Photo unavailable }
        <span>{{images().length===1?'View photo':'View all '+images().length+' photos'}}</span>
      </button>
      @if(images().length>1) {
        <div class="rail">
          @for(item of images(); track item.id; let i=$index) {
            <button [attr.aria-pressed]="photo.id===item.id" (click)="index.set(i)" [attr.aria-label]="label()+' photo '+(i+1)">
              <img [src]="src(item)" alt="" loading="lazy"/>
            </button>
          }
        </div>
      }
      <dialog #viewer [attr.aria-label]="label()+' photos'" (keydown.arrowleft)="move(-1)" (keydown.arrowright)="move(1)">
        <img [src]="src(photo)" [alt]="label()" (error)="failed.set(src(photo))" [hidden]="failed()===src(photo)"/>
        @if(failed()===src(photo)){ <p>Photo unavailable</p> }
        <footer>
          @if(images().length>1){
            <button (click)="move(-1)">Previous</button>
            <span aria-live="polite">{{index()+1}} of {{images().length}}</span>
            <button (click)="move(1)">Next</button>
          }
          <button autofocus (click)="viewer.close()">Close</button>
        </footer>
      </dialog>
    } @else { <p class="fallback">Photo unavailable</p> }
  `
})
export class Gallery {
  images=input.required<GalleryImage[]>();
  label=input.required<string>();
  compact=input(false);
  failed=signal('');
  index=signal(0);
  current=computed(()=>this.images()[this.index()]??this.images()[0]);
  src(image:GalleryImage) { return '/api/v1/images/'+image.id; }
  move(step:number) {
    const count=this.images().length;
    if(count) this.index.update(i=>(i+step+count)%count);
  }
}
