import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService, RunResult, ScheduledJobsService } from '../../api';
import { GuestAccess, privateJobsGuard } from '../../core/guest-access';
import Jobs from './jobs';

describe('Scheduled jobs',()=>{
  function setup(){
    const runSweep=vi.fn().mockReturnValue(of({outcome:'SUCCEEDED',processed:2,skipped:1,failed:0}));
    const csrf=vi.fn().mockReturnValue(of({}));
    const session=signal({role:'ADMIN',manualJobs:true});
    const expire=vi.fn();
    TestBed.configureTestingModule({providers:[
      {provide:GuestAccess,useValue:{session,expire,refresh:async()=>true}},
      {provide:ScheduledJobsService,useValue:{runSweep}},
      {provide:AuthService,useValue:{csrf}}]});
    const f=TestBed.createComponent(Jobs);
    f.detectChanges();
    return {f,c:f.componentInstance,runSweep,session,expire,csrf};
  }

  it('requires both an Admin session and private access',async()=>{
    const {session,c,runSweep}=setup();
    expect(await TestBed.runInInjectionContext(privateJobsGuard)).toBe(true);
    session.set({role:'ADMIN',manualJobs:false});
    expect(await TestBed.runInInjectionContext(privateJobsGuard)).toBe(false);
    await c.run('PAYMENT_HOLDS');
    expect(runSweep).not.toHaveBeenCalled();
    session.set({role:'GUEST',manualJobs:true});
    expect(await TestBed.runInInjectionContext(privateJobsGuard)).toBe(false);
  });

  it('requests only the selected job and shows the outcome',async()=>{
    const {f,c,runSweep,csrf}=setup();
    expect(f.nativeElement.querySelectorAll('article').length).toBe(7);
    for(const [job] of c.options) {
      await c.run(job);
      expect(runSweep).toHaveBeenLastCalledWith(job);
    }
    f.detectChanges();
    expect(csrf).toHaveBeenCalledTimes(7);
    expect(f.nativeElement.textContent).toContain('2 processed · 1 skipped · 0 failed');
  });

  it('prevents overlapping requests and reports partial and failed runs',async()=>{
    const {f,c,runSweep}=setup();
    const pending=new Subject<RunResult>();
    runSweep.mockReturnValueOnce(pending);
    const request=c.run('NO_SHOWS');
    await c.run('RECONCILIATION');
    expect(runSweep).toHaveBeenCalledOnce();
    pending.next({outcome:'PARTIAL'});
    await request;
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Some records failed');
    runSweep.mockReturnValueOnce(of({outcome:'FAILED'}));
    await c.run('NO_SHOWS');
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Sweep failed');
    expect(c.busy()).toBeNull();
  });

  it('handles lost responses, denied access and expired sessions without replay',async()=>{
    const {c,runSweep,expire}=setup();
    for(const status of [0,403,404,401]){
      runSweep.mockReturnValueOnce(throwError(()=>({status})));
      await c.run('INVENTORY');
      if(status!==401) expect(c.error()).toContain(status===0?'confirm':'unavailable');
    }
    expect(expire).toHaveBeenCalledOnce();
    expect(runSweep).toHaveBeenCalledTimes(4);
  });
});
