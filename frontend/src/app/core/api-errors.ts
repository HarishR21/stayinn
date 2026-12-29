import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { tap } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class ApiErrors {
  readonly message = signal('');
}

export const reportApiErrors: HttpInterceptorFn = (request, next) => {
  const errors = inject(ApiErrors);
  return next(request).pipe(
    tap({
      error: (response: unknown) => {
        if (!(response instanceof HttpErrorResponse)) return;
        const id = response.headers.get('X-Correlation-ID');
        errors.message.set('Request failed. Please try again.' + (id ? ' Reference ' + id : ''));
      },
    }),
  );
};
