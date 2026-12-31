import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AuthService, RunResult, ScheduledJobsService } from '../../api';
import { GuestAccess } from '../../core/guest-access';

const jobs=[
  ['PAYMENT_HOLDS','Payment holds','Every 30 seconds','Release rooms for unpaid bookings whose hold has expired.'],
  ['DATE_CHANGE_HOLDS','Date changes','Every 30 seconds','Release expired replacement holds and keep the original stay.'],
  ['NO_SHOWS','Missed arrivals','Every 5 minutes','Check confirmed arrivals past 23:59 in the hotel’s time zone.'],
  ['NOTIFICATIONS','Notifications','Every 10 seconds','Deliver pending inbox messages and emails, including retries that are due.'],
  ['AUTH_CLEANUP','Credential cleanup','Hourly','Remove expired verification codes and tokens.'],
  ['INVENTORY','Room inventory','Daily per hotel','Prepare missing nights when the local date changes.'],
  ['RECONCILIATION','Payments and refunds','Every 5 minutes','Check eligible orders and refunds against provider records.']
] as const;
type Job=typeof jobs[number][0];

@Component({
  imports:[DatePipe],
  template:`
    <p class="label">Private administration</p>
    <h1>Scheduled jobs</h1>
    <p>Run a sweep to check eligible records now. Deadlines stay the same. Each request and its result are recorded.</p>
    <section aria-label="Available jobs">
      @for(job of options;track job[0]){
        <article [attr.aria-labelledby]="job[0]">
          <div>
            <h2 [id]="job[0]">{{job[1]}}</h2>
            <span>{{job[2]}}</span>
          </div>
          <p>{{job[3]}}</p>
          <button [disabled]="!!busy()" (click)="run(job[0])">
            {{busy()===job[0]?'Running…':'Run sweep'}}<span class="sr-only"> for {{job[1]}}</span>
          </button>
          <div class="feedback" aria-live="polite">
            @if(active()===job[0]){
              @if(error()){<p role="alert">{{error()}}</p>}
              @if(result();as run){
                <strong>{{run.outcome==='SUCCEEDED'?'Sweep complete':run.outcome==='PARTIAL'?'Some records failed':'Sweep failed'}}</strong>
                <p>{{run.processed}} processed · {{run.skipped}} skipped · {{run.failed}} failed</p>
                <p>{{run.finishedAt | date:'medium'}} · {{run.durationMs}} ms</p>
                <small>Run {{run.runId}}</small>
              }
            }
          </div>
        </article>
      }
    </section>
  `,
  styles:`
    :host{width:min(100%,68rem);margin:2rem auto;min-width:0}
    .label{font-weight:700;font-size:.85rem;color:#005cc5}
    h1{font:800 clamp(2rem,4vw,3rem)/1.25 'Plus Jakarta Sans Variable',sans-serif;letter-spacing:-.04em}
    h2{font-weight:700;font-size:1.08rem}
    section{margin-top:1.8rem;display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,19rem),1fr));gap:1rem}
    article{display:grid;grid-template-rows:auto 1fr auto;align-items:start;gap:1rem;padding:1.2rem;border:1px solid var(--line);border-radius:1rem;background:white}
    article>div:first-child>span{display:inline-block;background:#e5f4ef;color:#075542;border-radius:.55rem;padding:.3rem .6rem;margin-top:.45rem;font-size:.83rem}
    article button{justify-self:start}
    p,span,small{color:#415877} p{line-height:1.55}
    button{background:#005cc5;color:white;border-radius:2rem;font-weight:650;padding:.75rem 1.25rem;cursor:pointer}
    button:disabled{background:#50688b;cursor:wait}
    button:hover:enabled{background:#003e88}
    button:focus-visible{outline:3px solid #005cc5;outline-offset:4px}
    .feedback{grid-column:1/-1;background:#f0f7ff;overflow-wrap:anywhere;border-radius:.75rem}
    .feedback:empty{display:none}
    .feedback:not(:empty){padding:1rem}
    [role=alert]{color:#992828}
    @media(max-width:720px){article{grid-template-columns:minmax(0,1fr);gap:.6rem}button{justify-self:start}}
  `
})
export default class Jobs {
  private readonly api=inject(ScheduledJobsService);
  private readonly auth=inject(AuthService);
  private readonly access=inject(GuestAccess);
  private readonly view=inject(DestroyRef);
  readonly options=jobs;
  readonly active=signal<Job|null>(null);
  readonly busy=signal<Job|null>(null);
  readonly result=signal<RunResult|null>(null);
  readonly error=signal('');

  async run(job:Job){
    if(this.busy() || !this.access.session()?.manualJobs) return;
    this.active.set(job);
    this.busy.set(job);
    this.result.set(null);
    this.error.set('');
    try {
      await firstValueFrom(this.auth.csrf());
      if(this.view.destroyed || !this.access.session()?.manualJobs) return;
      this.result.set(await firstValueFrom(this.api.runSweep(job)));
    } catch(failure) {
      const status=(failure as {status?:number}).status;
      if(status===401) this.access.expire();
      else this.error.set(status===403 || status===404 ? 'Scheduled jobs are unavailable for this account or environment.' :
        'Could not confirm the result. The sweep may have run. Check the job history with the operator before retrying.');
    } finally { this.busy.set(null); }
  }
}
