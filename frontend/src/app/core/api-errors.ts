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
        // These views present actionable errors inline. Anonymous session probes may return 401.
        if (/^\/api\/v1\/(scheduled-jobs|notifications|hotels|rooms|room-types|maintenance-blocks|hotel-submissions|cities|amenities|admin-invitations|registrations|password-resets|login-challenges|sessions|users|csrf)(\/|$)/.test(request.url)) return;
        const id = response.headers.get('X-Correlation-ID');
        errors.message.set('Request failed. Please try again.' + (id ? ' Reference ' + id : ''));
      },
    }),
  );
};
