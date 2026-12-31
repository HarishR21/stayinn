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
    expect(links('PARTNER')).toEqual(['/partner/dashboard','/partner/hotels','/notifications','/profile']);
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

  it('matches photos by city and state across pages and preserves the displayed quote context', async () => {
    TestBed.configureTestingModule({providers:[provideRouter(routes),provideHttpClient(),provideHttpClientTesting()]});
    const fixture=TestBed.createComponent(App);
    fixture.detectChanges();
    await TestBed.inject(Router).navigateByUrl('/');
    fixture.detectChanges();
    const http=TestBed.inject(HttpTestingController);
    const city={id:'1',name:'Chennai',state:'Tamil Nadu'};
    http.expectOne(r=>r.url.endsWith('/cities')).flush({items:[city],totalElements:12});
    http.expectOne(r=>r.params.get('search')==='Coimbatore').flush({items:[
      {id:'2',name:'Coimbatore',state:'Kerala'},
      {id:'3',name:'Coimbatore',state:'Tamil Nadu',active:false}
    ]});
    http.expectOne(r=>r.params.get('search')==='Bengaluru').flush({items:[
      {id:'4',name:'Bengaluru',state:'Karnataka'}
    ]});
    const query=http.expectOne(r=>r.url.endsWith('/hotels'));
    expect(query.request.params.get('cityId')).toBe('1');
    expect(query.request.params.get('room')).toBe('2,0');
    query.flush({items:[{hotelId:'a',name:'Garden Hotel',totalPrice:'4032.00',reviewCount:1,rating:'4.5'}]});
    fixture.detectChanges();
    const root:HTMLElement=fixture.nativeElement;
    expect(root.querySelectorAll('.place button')).toHaveLength(2);
    expect(root.querySelector('.place button[aria-label="Bengaluru"]')).toBeTruthy();
    expect(root.querySelector('.place button[aria-label="Coimbatore"]')).toBeNull();
    const link=root.querySelector<HTMLAnchorElement>('.listing')!;
    expect(link.textContent).toContain('₹4,032.00');
    expect(new URL(link.href).searchParams.get('checkIn')).toBe(query.request.params.get('checkIn'));
    expect(new URL(link.href).searchParams.get('room')).toBe('2,0');
  });

  for (const [path, title] of [['/', 'Find your place'], ['/about', 'From check-in']]) {
    it('renders ' + path, async () => {
      TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()] });
      const fixture = TestBed.createComponent(App);
      fixture.detectChanges();
      await TestBed.inject(Router).navigateByUrl(path);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('h1').textContent).toContain(title);
      for (const [href, label] of [['/swagger-ui.html', 'Swagger UI'], ['/v3/api-docs', 'OpenAPI Specification']]) {
        const link: HTMLAnchorElement = fixture.nativeElement.querySelector(`footer a[href="${href}"]`);
        expect(link.textContent).toBe(label);
        expect(link.target).toBe('_blank');
        expect(link.relList.contains('noopener')).toBe(true);
      }
      expect(fixture.nativeElement.querySelector('footer a[href="/about#booking-help"]')?.textContent).toContain('Booking FAQs');
    });
  }
});
