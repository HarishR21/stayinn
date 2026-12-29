export * from './administration.service';
import { AdministrationService } from './administration.service';
export * from './auth.service';
import { AuthService } from './auth.service';
export const APIS = [AdministrationService, AuthService];
