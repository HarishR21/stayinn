package com.stayinn.jobs;

import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** Fail closed on missing settings, public profiles or mixed deployment profiles. */
public class PrivateSweeps implements Condition {
    public static boolean enabled(Environment env) {
        var profiles=env.getActiveProfiles();
        return profiles.length==1 && ("development".equals(profiles[0]) || "demo".equals(profiles[0]))
            && env.getProperty("stayinn.jobs.manual",Boolean.class,false);
    }

    @Override public boolean matches(ConditionContext context,AnnotatedTypeMetadata metadata) {
        return enabled(context.getEnvironment());
    }
}
