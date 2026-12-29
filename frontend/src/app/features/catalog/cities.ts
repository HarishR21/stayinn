import { Component, signal } from '@angular/core';
import { ReactiveFormsModule, Validators as V } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { City, CityPage } from '../../api';
import { CatalogList } from './catalog-list';

@Component({
  selector:'city-catalog',
  imports:[ReactiveFormsModule,MatButton],
  templateUrl:'./cities.html',
  styleUrls:['../auth/auth.css','../auth/accounts.css','./catalog.css']
})
export class Cities extends CatalogList<CityPage> {
  readonly selected=signal<City|null>(null);
  readonly transition=signal(false);
  readonly form=this.fb.group({
    name:['',[V.required,V.pattern(/\S/),V.maxLength(100)]],
    state:['',V.required]
  });

  constructor() { super(); void this.load(); }

  protected fetch(search:string,filter:string,page:number,size:number) {
    return this.api.listCities(search,filter || 'ALL',page,size);
  }

  open(row:City|null=null,transition=false) {
    this.selected.set(row);
    this.transition.set(transition);
    this.form.reset({name:row?.name ?? '',state:row?.state ?? ''});
    this.show();
  }

  async save() {
    const row=this.selected();
    if (row && this.transition()) {
      const version=row.version!;
      return row.active
        ? this.commit(()=>this.api.deactivateCity(row.id!,{version}),'City deactivated.')
        : this.commit(()=>this.api.editCity(row.id!,{version,active:true}),'City reactivated.');
    }
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const fields=this.form.getRawValue();
    return row
      ? this.commit(()=>this.api.editCity(row.id!,{...fields,version:row.version!}),'City updated.')
      : this.commit(()=>this.api.addCity(fields),'City added.');
  }
}
