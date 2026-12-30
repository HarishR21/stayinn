import { ElementRef, inject, signal } from '@angular/core';
import { FormBuilder } from '@angular/forms';
import { firstValueFrom, Observable } from 'rxjs';
import { AuthService, CatalogService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

type Page = {page?:number; size?:number; totalElements?:number; items?:unknown[]};

export abstract class CatalogList<T extends Page> {
  protected readonly api=inject(CatalogService);
  protected readonly fb=inject(FormBuilder).nonNullable;
  private readonly auth=inject(AuthService);
  private readonly access=inject(GuestAccess);
  private readonly host=inject(ElementRef<HTMLElement>);
  readonly filters=this.fb.group({search:'',filter:'',size:10});
  readonly data=signal<T|null>(null);
  readonly busy=signal(false);
  readonly error=signal('');
  readonly dialogError=signal('');
  readonly notice=signal('');
  private applied=this.filters.getRawValue();

  protected abstract fetch(search:string,filter:string,page:number,size:number):Observable<T>;

  async load(page=0,apply=true) {
    if (this.busy()) return;
    if (apply) {
      this.applied=this.filters.getRawValue();
      this.notice.set('');
    }
    const {search,filter,size}=this.applied;
    this.error.set('');
    this.busy.set(true);
    try {
      let result=await firstValueFrom(this.fetch(search.trim(),filter,page,size));
      if (page && !result.items?.length) result=await firstValueFrom(this.fetch(search.trim(),filter,0,size));
      this.data.set(result);
    } catch (e:any) {
      this.data.set(null);
      if (e.status===401 || e.status===403) this.access.expire();
      else this.error.set('Unable to load entries. Please try again.');
    } finally { this.busy.set(false); }
  }

  private get dialog() { return this.host.nativeElement.querySelector('dialog')!; }

  protected show() {
    this.dialogError.set('');
    this.notice.set('');
    this.error.set('');
    this.dialog.showModal();
  }

  protected async commit(request:()=>Observable<unknown>,message:string) {
    if (this.busy()) return;
    this.busy.set(true);
    this.dialogError.set('');
    try {
      await firstValueFrom(this.auth.csrf());
      await firstValueFrom(request());
      this.dialog.close();
      this.notice.set(message);
    } catch (e:any) {
      if (e.status===401 || e.status===403) {
        this.dialog.close();
        this.access.expire();
      } else if (e.error?.code==='CATALOG_STALE') {
        this.dialog.close();
        this.error.set(e.error.detail);
      } else this.dialogError.set(e.error?.detail ?? 'Unable to save. Please try again.');
      return;
    } finally { this.busy.set(false); }
    await this.load(this.data()?.page ?? 0,false);
  }
}
