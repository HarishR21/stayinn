import { GuestAccess } from './core/guest-access';
import { ApiErrors } from './core/api-errors';
import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly access = inject(GuestAccess);
  constructor() { void this.access.refresh(); }
  protected readonly errors = inject(ApiErrors);
}
