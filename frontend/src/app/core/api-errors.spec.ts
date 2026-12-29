import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, HttpRequest, HttpHeaders } from '@angular/common/http';
import { throwError, firstValueFrom } from 'rxjs';
import { ApiErrors, reportApiErrors } from './api-errors';

describe('API feedback', () => {
  it('keeps login messages inline and gives other errors a correlation reference',async () => {
    const errors = TestBed.inject(ApiErrors);
    const failure = new HttpErrorResponse({status:401,headers:new HttpHeaders({'X-Correlation-ID':'test-id'})});
    const request = (url:string) => TestBed.runInInjectionContext(() =>
      firstValueFrom(reportApiErrors(new HttpRequest('GET',url),()=>throwError(()=>failure))));
    await expect(request('/api/v1/login-challenges')).rejects.toBe(failure);
    expect(errors.message()).toBe('');
    await expect(request('/api/v1/unknown')).rejects.toBe(failure);
    expect(errors.message()).toContain('test-id');
  });
});
