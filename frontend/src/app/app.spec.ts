import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { GuestAccess } from './core/guest-access';
import { App } from './app';
import { routes } from './app.routes';

describe('StayInn', () => {
  it('changes workspace navigation with role, approval and private job access', () => {
    TestBed.configureTestingModule({providers:[provideRouter(routes), provideHttpClient(), provideHttpClientTesting()]});
    const fixture=TestBed.createComponent(App);
    const access=TestBed.inject(GuestAccess);
    function links(role:string,status='ACTIVE',manualJobs=false) {
      access.session.set({role,status,manualJobs});
      fixture.detectChanges();
      return Array.from(fixture.nativeElement.querySelectorAll('#tools a'),(a:any)=>a.getAttribute('href'));
    }
    expect(links('ADMIN')).toContain('/admin/accounts');
    expect(links('ADMIN')).not.toContain('/admin/jobs');
    expect(links('ADMIN','ACTIVE',true)).toContain('/admin/jobs');
    expect(links('PARTNER')).toEqual(['/partner/hotels','/partner/hotels/new','/notifications']);
    expect(links('PARTNER','REJECTED')).toEqual([]);
    expect(links('GUEST')).toEqual([]);
  });

  it('keeps search usable when the optional city list fails', async () => {
    TestBed.configureTestingModule({providers:[provideRouter(routes),provideHttpClient(),provideHttpClientTesting()]});
    const fixture=TestBed.createComponent(App);
    fixture.detectChanges();
    await TestBed.inject(Router).navigateByUrl('/');
    fixture.detectChanges();
    const request=TestBed.inject(HttpTestingController).expectOne(r=>r.url.endsWith('/cities'));
    expect(request.request.params.get('size')).toBe('10');
    request.flush({}, {status:503,statusText:'Unavailable'});
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.destinations')).toBeNull();
    expect(fixture.nativeElement.querySelector('stay-search input')).toBeTruthy();
  });

  for (const [path, title] of [['/', 'Find your place'], ['/about', 'From check-in']]) {
    it('renders ' + path, async () => {
      TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()] });
      const fixture = TestBed.createComponent(App);
      fixture.detectChanges();
      await TestBed.inject(Router).navigateByUrl(path);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('h1').textContent).toContain(title);
      expect(fixture.nativeElement.querySelector('a[href="/swagger-ui.html"]')).toBeTruthy();
    });
  }
});
