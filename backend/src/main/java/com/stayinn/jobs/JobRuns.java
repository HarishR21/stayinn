package com.stayinn.jobs;

import io.micrometer.core.instrument.MeterRegistry;
import java.sql.Timestamp;
import java.time.*;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobRuns {
    public enum Job { PAYMENT_HOLDS, DATE_CHANGE_HOLDS, NO_SHOWS, NOTIFICATIONS, AUTH_CLEANUP, INVENTORY, RECONCILIATION }
    public enum Origin { STARTUP, SCHEDULED, MANUAL }
    public record RunResult(UUID runId,Job jobName,Instant startedAt,Instant finishedAt,long durationMs,
                            String outcome,int processed,int skipped,int failed) {}

    private final JdbcClient db;
    private final Clock clock;
    private final MeterRegistry metrics;

    // Commit the request before domain work. No outer transaction may span SMTP or provider calls.
    @Transactional(propagation=Propagation.NOT_SUPPORTED)
    public RunResult execute(Job job,Origin origin,UUID admin,Consumer<Work> action) {
        var id=UUID.randomUUID();
        var start=clock.instant();
        db.sql("""
            insert into scheduled_job_run(id,job_name,origin,requested_by,started_at,outcome)
            values (?,?,?,?,?,'RUNNING')
            """).params(id,job.name(),origin.name(),admin,Timestamp.from(start)).update();
        var work=new Work();
        try {
            action.accept(work);
        } catch(RuntimeException ex) {
            work.failed();
            log.warn("Job {} run {} stopped ({})",job,id,ex.getClass().getSimpleName());
        }
        var end=clock.instant();
        long elapsed=Math.max(0,Duration.between(start,end).toMillis());
        String outcome=work.failed==0?"SUCCEEDED":work.processed>0?"PARTIAL":"FAILED";
        db.sql("""
            update scheduled_job_run set finished_at=?,duration_ms=?,outcome=?,processed=?,skipped=?,failed=? where id=?
            """).params(Timestamp.from(end),elapsed,outcome,work.processed,work.skipped,work.failed,id).update();
        metrics.timer("stayinn.job.duration","job",job.name(),"outcome",outcome).record(Duration.ofMillis(elapsed));
        return new RunResult(id,job,start,end,elapsed,outcome,work.processed,work.skipped,work.failed);
    }

    // Do not classify another instance's recent runs as interrupted during a rolling restart.
    // This only repairs history. Domain locks and deadlines determine eligibility independently.
    public int recoverHistory() {
        var now=Timestamp.from(clock.instant());
        return db.sql("""
            update scheduled_job_run set finished_at=:now,outcome='INTERRUPTED',
                duration_ms=(extract(epoch from (cast(:now as timestamptz)-started_at))*1000)::bigint
            where outcome='RUNNING' and started_at<=cast(:now as timestamptz)-interval '1 hour'
            """).param("now",now).update();
    }
}
