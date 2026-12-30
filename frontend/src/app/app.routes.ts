import { adminGuard, applicantGuard, partnerGuard, guestGuard, visitorGuard } from './core/guest-access';
import { Routes } from '@angular/router';

export const routes: Routes = [
  { path:'admin/hotel-submissions', data:{admin:true}, canActivate:[adminGuard], title:'Hotel submissions | StayInn', loadComponent:()=>import('./features/partner/hotels') },
  { path:'admin/hotel-submissions/:id', data:{admin:true}, canActivate:[adminGuard], title:'Hotel review | StayInn', loadComponent:()=>import('./features/hotel/detail') },
  { path:'partner/hotels/new', canActivate:[partnerGuard], title:'Add hotel | StayInn', loadComponent:()=>import('./features/hotel/wizard') },
  { path:'partner/hotels/:id/rooms', canActivate:[partnerGuard], canDeactivate:[(view:{canLeave():boolean})=>view.canLeave()],
    title:'Room management | StayInn', loadComponent:()=>import('./features/inventory/management') },
  { path:'partner/hotels/:id/edit', canActivate:[partnerGuard], canDeactivate:[(view:{canLeave():boolean})=>view.canLeave()],
    title:'Edit hotel | StayInn', loadComponent:()=>import('./features/hotel/editor') },
  { path:'partner/hotels/:id/correct', canActivate:[partnerGuard], title:'Correct listing | StayInn', loadComponent:()=>import('./features/hotel/wizard') },
  { path:'admin/catalogs', canActivate:[adminGuard], title:'Catalogs | StayInn', loadComponent:()=>import('./features/catalog/catalogs') },
  { path:'partner/hotels/:id', canActivate:[partnerGuard], title:'Hotel details | StayInn', loadComponent:()=>import('./features/hotel/detail') },
  { path:'partner/hotels', canActivate:[partnerGuard], title:'My hotels | StayInn', loadComponent:()=>import('./features/partner/hotels') },
  { path:'admin/partner-applications', canActivate:[adminGuard], title:'Partner applications | StayInn', loadComponent:()=>import('./features/partner/queue') },
  { path:'partner/application', canActivate:[applicantGuard], title:'Partner application | StayInn', loadComponent:()=>import('./features/partner/application') },
  { path: '', title: 'StayInn | Stays across India', loadComponent: () => import('./features/home') },
  { path: 'about', title: 'About StayInn', loadComponent: () => import('./features/about') },
  { path:'admin/accounts', canActivate:[adminGuard], title:'Accounts | StayInn', loadComponent:()=>import('./features/auth/accounts') },
  { path:'profile', canActivate:[guestGuard], title:'Your profile | StayInn', loadComponent:()=>import('./features/auth/profile') },
  { path:'activate-admin', title:'Activate Admin account | StayInn', loadComponent:()=>import('./features/auth/activate-admin') },
  { path:'forgot-password', title:'Forgot password | StayInn', loadComponent:()=>import('./features/auth/recovery') },
  { path:'reset-password', title:'Reset password | StayInn', loadComponent:()=>import('./features/auth/recovery') },
  { path:'login', canActivate:[visitorGuard], title:'Sign in | StayInn', loadComponent:()=>import('./features/auth/login') },
  { path:'register/partner', data:{partner:true}, canActivate:[visitorGuard], title:'Partner registration | StayInn', loadComponent:()=>import('./features/auth/register') },
  { path:'register', canActivate:[visitorGuard], title:'Create account | StayInn', loadComponent:()=>import('./features/auth/register') },
  { path: '**', redirectTo: '' },
];
