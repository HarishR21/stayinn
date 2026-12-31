package com.stayinn.jobs;

import com.stayinn.auth.AccountService;
import com.stayinn.auth.AuthFailure;
import com.stayinn.jobs.JobRuns.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Conditional;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Conditional(PrivateSweeps.class)
@RequiredArgsConstructor
@Tag(name="Scheduled jobs",description="Private development and demo only. Requires an active Admin session and CSRF token.")
public class JobController {
    private final AccountService accounts;
    private final Sweeps sweeps;

    @PostMapping(value="/api/v1/scheduled-jobs/{jobName}/runs",produces="application/json")
    @Operation(summary="API-JOB-01 Run one normal sweep",description="No query string or request body. Uses current deadlines. Returns the recorded result, including failures. Invalid input 400, missing session 401, forbidden 403.")
    public RunResult runSweep(@PathVariable Job jobName,HttpServletRequest request,Authentication auth) throws IOException {
        var admin=accounts.admin(auth,request.getSession(false));
        // Spring Security may expose its validated CSRF token as a servlet parameter.
        if(request.getQueryString()!=null || request.getParameterMap().keySet().stream().anyMatch(k->!"_csrf".equals(k)) ||
            request.getContentType()!=null && request.getContentType().startsWith("multipart/") ||
            request.getContentLengthLong()>0 || request.getInputStream().read()!=-1)
            throw new AuthFailure(400,"VALIDATION_FAILED");
        return sweeps.run(jobName,Origin.MANUAL,admin);
    }
}
