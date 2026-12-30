import { Component, signal } from '@angular/core';
import { ReactiveFormsModule, Validators as V } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { Amenity, AmenityPage } from '../../api';
import { CatalogList } from './catalog-list';

@Component({
  selector:'amenity-catalog',
  imports:[ReactiveFormsModule,MatButton],
  templateUrl:'./amenities.html',
  styleUrls:['../auth/auth.css','../auth/accounts.css','./catalog.css']
})
export class Amenities extends CatalogList<AmenityPage> {
  readonly selected=signal<Amenity|null>(null);
  readonly scopes=[
    {value:'HOTEL',label:'Hotel only'},
    {value:'ROOM_TYPE',label:'Room type only'},
    {value:'BOTH',label:'Hotel and room type'}
  ] as const;
  readonly form=this.fb.group({
    name:['',[V.required,V.pattern(/\S/),V.maxLength(100)]],
    scope:this.fb.control<Amenity.ScopeEnum|''>('',V.required)
  });

  constructor() { super(); void this.load(); }

  protected fetch(search:string,filter:string,page:number,size:number) {
    return this.api.listAmenities(search,filter,'',page,size);
  }

  label(value?:Amenity.ScopeEnum) {
    return this.scopes.find(option=>option.value===value)?.label;
  }

  open(row:Amenity|null=null) {
    this.selected.set(row);
    this.form.reset({name:row?.name ?? '',scope:row?.scope ?? ''});
    this.show();
  }

  async save() {
    this.form.markAllAsTouched();
    const {name,scope}=this.form.getRawValue();
    if (this.form.invalid || !scope) return;
    const row=this.selected();
    return row
      ? this.commit(()=>this.api.editAmenity(row.id!,{name,scope,version:row.version!}),'Amenity updated.')
      : this.commit(()=>this.api.addAmenity({name,scope}),'Amenity added.');
  }
}
