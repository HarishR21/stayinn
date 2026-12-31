package com.stayinn.jobs;

import com.stayinn.jobs.JobRuns.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchedulesTests {
    @Test void allClocksDispatchTheSameWorkersAfterStartup() throws Exception {
        var sweeps=mock(Sweeps.class);
        var schedules=new Schedules(sweeps);
        schedules.startup();
        var defaults=Map.of("holds","*/30 * * * * *","moves","*/30 * * * * *",
            "noShows","0 */5 * * * *","delivery","*/10 * * * * *","cleanup","0 0 * * * *",
            "inventory","0 * * * * *","reconciliation","0 */5 * * * *");
        var env=new MockEnvironment();
        for(var entry:defaults.entrySet()) {
            var method=Schedules.class.getDeclaredMethod(entry.getKey());
            var schedule=method.getAnnotation(Scheduled.class);
            assertEquals("UTC",schedule.zone());
            assertEquals(entry.getValue(),env.resolveRequiredPlaceholders(schedule.cron()));
            method.invoke(schedules);
        }
        for(Job job:Job.values()) {
            verify(sweeps).run(job,Origin.STARTUP,null);
            verify(sweeps).run(job,Origin.SCHEDULED,null);
        }
        verifyNoMoreInteractions(sweeps);
    }

    @Test void privateProfileAndExplicitEnablementMustAgree() {
        var env=new MockEnvironment();
        env.setActiveProfiles("development");
        assertFalse(PrivateSweeps.enabled(env));
        env.setProperty("stayinn.jobs.manual","true");
        assertTrue(PrivateSweeps.enabled(env));
        env.setActiveProfiles("demo");
        assertTrue(PrivateSweeps.enabled(env));
        env.setActiveProfiles("demo","production");
        assertFalse(PrivateSweeps.enabled(env));
        env.setActiveProfiles("production");
        assertFalse(PrivateSweeps.enabled(env));
    }
}
