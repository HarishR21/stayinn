package com.stayinn.config;

import com.stayinn.jobs.PrivateSweeps;
import org.springframework.core.env.Environment;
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
    SecurityFilterChain security(HttpSecurity http, ApiErrors errors,Environment environment) {
        boolean manual=PrivateSweeps.enabled(environment);
        return http
            .logout(logout -> logout.disable())
            .addFilterBefore(new SessionExpiry(clock()), org.springframework.security.web.csrf.CsrfFilter.class)
            .csrf(csrf -> csrf.spa())
            .requestCache(cache -> cache.disable())
            .authorizeHttpRequests(auth -> {
                if(manual) auth.requestMatchers(HttpMethod.POST,"/api/v1/scheduled-jobs/*/runs").hasRole("ADMIN");
                auth
                .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                    "/v3/api-docs", "/v3/api-docs/**", "/actuator/health/**", "/actuator/metrics/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/password-resets",
                    "/api/v1/password-resets/complete").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/csrf","/api/v1/cities","/api/v1/amenities","/api/v1/hotels").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/v1/cities","/api/v1/cities/*/deactivate",
                    "/api/v1/amenities").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH,"/api/v1/cities/*","/api/v1/amenities/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/registrations",
                    "/api/v1/registrations/*/resend", "/api/v1/registrations/*/verify").anonymous()
                .requestMatchers(HttpMethod.POST, "/api/v1/sessions/password", "/api/v1/login-challenges",
                    "/api/v1/login-challenges/*/verify").anonymous()
                .requestMatchers(HttpMethod.POST,"/api/v1/admin-invitations/accept").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/v1/admin-invitations","/api/v1/users/*/reactivate").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v1/users","/api/v1/partner-applications").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v1/partner-applications/mine").hasRole("RESTRICTED_PARTNER")
                .requestMatchers(HttpMethod.POST,"/api/v1/partner-applications/mine/resubmit").hasRole("RESTRICTED_PARTNER")
                .requestMatchers(HttpMethod.POST,"/api/v1/partner-applications/*/approve",
                    "/api/v1/partner-applications/*/reject").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/v1/users/*/deactivate").hasAnyRole("GUEST","PARTNER","ADMIN")
                .requestMatchers("/api/v1/sessions/current").authenticated()
                .requestMatchers("/api/v1/users/me","/api/v1/users/me/change-password").hasAnyRole("GUEST","PARTNER","ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v1/images/*").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/v1/hotel-submissions","/api/v1/hotel-submissions/*")
                    .hasAnyRole("PARTNER","ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v1/hotels/*/commission").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT,"/api/v1/hotels/*/commission").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v1/hotels/*","/api/v1/hotels/*/reviews").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/v1/hotels","/api/v1/hotels/*/resubmit").hasRole("PARTNER")
                .requestMatchers(HttpMethod.PATCH,"/api/v1/hotels/*").hasRole("PARTNER")
                .requestMatchers(HttpMethod.POST,"/api/v1/hotels/*/suspend","/api/v1/hotels/*/reactivate").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/v1/hotels/*/approve","/api/v1/hotels/*/reject").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/v1/hotels/*/quotes").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/v1/hotels/*/availability").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/v1/hotels/*/availability-calendar").hasRole("PARTNER")
                .requestMatchers("/api/v1/room-types/*/price-overrides","/api/v1/room-types/*/price-overrides/*/*")
                    .hasRole("PARTNER")
                .requestMatchers("/api/v1/rooms/*/maintenance-blocks","/api/v1/maintenance-blocks/*/release").hasRole("PARTNER")
                .requestMatchers("/api/v1/hotels/*/room-types","/api/v1/hotels/*/rooms",
                    "/api/v1/rooms/*","/api/v1/room-types/*").hasRole("PARTNER")
                .requestMatchers(HttpMethod.POST,"/api/v1/coupon-previews").hasRole("GUEST")
                .requestMatchers(HttpMethod.GET,"/api/v1/bookings/*/check-out-preview").hasRole("PARTNER")
                .requestMatchers(HttpMethod.POST,"/api/v1/bookings/*/check-out").hasRole("PARTNER")
                .requestMatchers(HttpMethod.GET,"/api/v1/hotels/*/front-desk","/api/v1/hotels/*/occupancy","/api/v1/bookings/*/room-options").hasRole("PARTNER")
                .requestMatchers(HttpMethod.POST,"/api/v1/bookings/*/desk-payments","/api/v1/bookings/*/check-in").hasRole("PARTNER")
                .requestMatchers("/api/v1/bookings","/api/v1/bookings/**","/api/v1/payment-attempts/**").hasRole("GUEST")
                .requestMatchers("/api/v1/coupons","/api/v1/coupons/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v1/reports/summary","/api/v1/reports/hotel-days",
                    "/api/v1/reports/arrivals","/api/v1/reports/cities").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v1/notifications").hasAnyRole("GUEST","PARTNER","ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/v1/notifications/*/mark-read","/api/v1/notifications/mark-all-read")
                    .hasAnyRole("GUEST","PARTNER","ADMIN")
                .requestMatchers("/api/v1/**").denyAll()
                .anyRequest().authenticated();
            })
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, cause) -> {
                    if (req.getRequestURI().startsWith("/api/v1/") &&
                            !(manual && req.getRequestURI().matches("/api/v1/scheduled-jobs/[^/]+/runs")) &&
                            !req.getRequestURI().matches("/api/v1/reports/(summary|hotel-days|arrivals|cities)") &&
                            !req.getRequestURI().matches("/api/v1/notifications(/mark-all-read|/[^/]+/mark-read)?") &&
                            !req.getRequestURI().startsWith("/api/v1/partner-applications") &&
                            !req.getRequestURI().matches("/api/v1/(cities|amenities|hotels|room-types|rooms|maintenance-blocks|hotel-submissions|coupons|coupon-previews|bookings|payment-attempts)(/.*)?") &&
                            !java.util.Set.of("/api/v1/sessions/current","/api/v1/users/me","/api/v1/users/me/change-password").contains(req.getRequestURI()))
                        errors.write(res, 404, "RESOURCE_NOT_FOUND");
                    else errors.write(res, 401, "AUTHENTICATION_REQUIRED");
                })
                .accessDeniedHandler((req,res,cause)->{
                    if(!manual && req.getRequestURI().startsWith("/api/v1/scheduled-jobs/"))
                        errors.write(res,404,"RESOURCE_NOT_FOUND");
                    else errors.write(res,403,cause instanceof CsrfException ? "CSRF_INVALID" : "ACCESS_DENIED");
                }))
            .build();
    }
}
