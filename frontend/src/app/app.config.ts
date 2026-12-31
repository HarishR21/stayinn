import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { reportApiErrors } from './core/api-errors';
import { provideApi } from './api/provide-api';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withInMemoryScrolling } from '@angular/router';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptors([reportApiErrors])),
    provideApi(''),
    provideRouter(routes,withInMemoryScrolling({anchorScrolling:'enabled'}))
  ]
};
