import { Component, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ReactiveFormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { CouponPage, CouponsService } from '../../api';
import { CatalogList } from '../catalog/catalog-list';

@Component({
  imports:[DatePipe,ReactiveFormsModule,MatButton],
  styleUrls:['../auth/auth.css','../auth/accounts.css','../catalog/catalog.css'],
  templateUrl:'coupons.html'
})
export default class Coupons extends CatalogList<CouponPage> {
  private coupons=inject(CouponsService);
  constructor() { super(); void this.load(); }

  protected fetch(search:string,status:string,page:number,size:number) {
    return this.coupons.listCoupons(search,status||'ALL',page,size);
  }
}
