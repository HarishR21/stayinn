import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  imports:[RouterLink],
  styleUrl:'../auth/auth.css',
  template:`
    <section class="max-w-4xl mx-auto my-10">
      <p class="text-sm font-semibold text-emerald-800 mb-2">Partner account approved</p>
      <h1>My hotels</h1>
      <div class="mt-6 rounded-3xl border border-slate-200 bg-slate-50 text-center px-6 py-16">
        <h2 class="text-xl font-bold">No hotels yet</h2>
        <p class="lead">Your account is active. Each hotel needs a separate review before it can appear in search.</p>
        <a class="link" routerLink="/profile">View your profile</a>
      </div>
    </section>`
})
export default class Hotels {}
