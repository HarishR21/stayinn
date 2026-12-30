export * from './administration.service';
import { AdministrationService } from './administration.service';
export * from './auth.service';
import { AuthService } from './auth.service';
export * from './catalog.service';
import { CatalogService } from './catalog.service';
export * from './partners.service';
import { PartnersService } from './partners.service';
export const APIS = [AdministrationService, AuthService, CatalogService, PartnersService];
