import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', title: 'StayInn | Stays across India', loadComponent: () => import('./features/home') },
  { path: 'about', title: 'About StayInn', loadComponent: () => import('./features/about') },
  { path:'register', title:'Create account | StayInn', loadComponent:()=>import('./features/auth/register') },
  { path: '**', redirectTo: '' },
];
