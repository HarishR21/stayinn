package com.stayinn.config;

import com.stayinn.shared.ApiErrors;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;

@Configuration
class WebSecurity {
    @Bean
    org.springframework.security.crypto.password.PasswordEncoder passwords() {
        return new org.springframework.security.crypto.argon2.Argon2PasswordEncoder(16, 32, 1, 19456, 2);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, ApiErrors errors) {
        return http
            .csrf(csrf -> csrf.spa())
            .requestCache(cache -> cache.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                    "/v3/api-docs", "/v3/api-docs/**", "/actuator/health/**", "/actuator/metrics/**").permitAll()
                // Public GETs reach MVC's 404 handler until the first application routes are enabled.
                .requestMatchers(HttpMethod.GET, "/api/v1/**").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, cause) -> errors.write(res, 401, "AUTHENTICATION_REQUIRED"))
                .accessDeniedHandler((req, res, cause) -> errors.write(res, 403,
                    cause instanceof CsrfException ? "CSRF_INVALID" : "ACCESS_DENIED")))
            .build();
    }
}
