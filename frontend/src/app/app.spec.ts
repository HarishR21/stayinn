import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

describe('StayInn', () => {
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
