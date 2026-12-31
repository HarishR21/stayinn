package com.stayinn;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@Import({TestcontainersConfiguration.class, BackendApplicationTests.Probe.class})
@org.springframework.test.context.ActiveProfiles("demo")
@SpringBootTest(properties="stayinn.jobs.manual=true")
@AutoConfigureMockMvc
class BackendApplicationTests {
    @Autowired MockMvc mvc;
    @Autowired com.stayinn.jobs.JobRuns jobs;
    @Autowired org.springframework.jdbc.core.simple.JdbcClient db;

    @Test void failedRunSurvivesAndRetryHasIndependentHistory() {
        var job=com.stayinn.jobs.JobRuns.Job.AUTH_CLEANUP;
        var origin=com.stayinn.jobs.JobRuns.Origin.SCHEDULED;
        var failed=jobs.execute(job,origin,null,w->{throw new IllegalStateException("private");});
        var retry=jobs.execute(job,origin,null,w->{w.processed();w.skipped();});
        org.junit.jupiter.api.Assertions.assertEquals("FAILED",failed.outcome());
        org.junit.jupiter.api.Assertions.assertEquals("SUCCEEDED",retry.outcome());
        org.junit.jupiter.api.Assertions.assertEquals(2,db.sql("""
            select count(*) from scheduled_job_run where finished_at is not null and duration_ms>=0 and
                ((id=? and failed=1) or (id=? and processed=1 and skipped=1))
            """).params(failed.runId(),retry.runId()).query(Integer.class).single());
        db.sql("""
            insert into scheduled_job_run(id,job_name,origin,started_at,outcome)
            values (gen_random_uuid(),'AUTH_CLEANUP','SCHEDULED',now()-interval '2 hours','RUNNING')
            """).update();
        org.junit.jupiter.api.Assertions.assertEquals(1,jobs.recoverHistory());
        org.junit.jupiter.api.Assertions.assertEquals(0,jobs.recoverHistory());
    }

    @RestController
    @io.swagger.v3.oas.annotations.Hidden
    static class Probe {
        record Input(@NotBlank String name) {}
        @PostMapping("/probe")
        void fail(@Valid @RequestBody Input body) {
            throw new IllegalStateException("sensitive");
        }
    }

    @Autowired org.springframework.session.SessionRepository<?> sessions;
    @Autowired org.flywaydb.core.Flyway flyway;

    @Autowired com.stayinn.jobs.Sweeps sweeps;
    @Autowired io.micrometer.core.instrument.MeterRegistry registry;

    @Test void everyWorkerReportsDurationAndResult() {
        for(var job:com.stayinn.jobs.JobRuns.Job.values()) {
            var result=sweeps.run(job,com.stayinn.jobs.JobRuns.Origin.STARTUP,null);
            org.junit.jupiter.api.Assertions.assertEquals("SUCCEEDED",result.outcome(),job.name());
            org.junit.jupiter.api.Assertions.assertTrue(registry.get("stayinn.job.duration")
                .tags("job",job.name(),"outcome","SUCCEEDED").timer().count()>0);
        }
    }

    @Test
    void migrationRerunPreservesJdbcSession() {
        verifyPersistence(sessions);
    }

    private <S extends org.springframework.session.Session> void verifyPersistence(
            org.springframework.session.SessionRepository<S> sessions) {
        var session = sessions.createSession();
        session.setAttribute("marker", "persisted");
        sessions.save(session);
        try {
            org.junit.jupiter.api.Assertions.assertEquals(0, flyway.migrate().migrationsExecuted);
            String marker = sessions.findById(session.getId()).getAttribute("marker");
            org.junit.jupiter.api.Assertions.assertEquals("persisted", marker);
        } finally {
            sessions.deleteById(session.getId());
        }
    }

    @Test
    void exportContract() throws Exception {
        var bytes = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/v1/scheduled-jobs/{jobName}/runs'].post.operationId").value("runSweep"))
            .andExpect(jsonPath("$.openapi").exists()).andExpect(jsonPath("$.paths['/probe']").doesNotExist())
            .andReturn().getResponse().getContentAsByteArray();
        Files.write(Path.of("target/openapi.json"), bytes);
    }

    @Test
    void unknownApiReturnsJson() throws Exception {
        mvc.perform(get("/api/v1/unknown")).andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void csrfRequired() throws Exception {
        mvc.perform(post("/probe")).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }

    @Test
    @org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
    void validationAndServerErrorsAreSafe(org.springframework.boot.test.system.CapturedOutput logs) throws Exception {
        for (String value : new String[]{"", "sensitive"}) {
            int expected = value.isEmpty() ? 400 : 500;
            var result = mvc.perform(post("/probe").with(user("fixture")).with(csrf())
                    .contentType("application/json").content("{\"name\":\"" + value + "\"}"))
                .andExpect(status().is(expected)).andExpect(jsonPath("$.status").value(expected))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("sensitive"))));
            String id = result.andReturn().getResponse().getHeader("X-Correlation-ID");
            result.andExpect(jsonPath("$.correlationId").value(id));
            org.junit.jupiter.api.Assertions.assertTrue(logs.getAll().lines().anyMatch(line->
                line.contains(id) && line.contains("completed with status "+expected) && !line.contains("sensitive")));
            if (expected == 400) result.andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
        }
    }
}
