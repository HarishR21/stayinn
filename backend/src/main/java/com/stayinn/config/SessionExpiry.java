package com.stayinn.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor
class SessionExpiry extends OncePerRequestFilter {
    private final Clock clock;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var session = request.getSession(false);
        if (session != null && session.getAttribute("absoluteExpiry") instanceof Instant end) {
            Instant now = clock.instant();
            Instant last = (Instant) session.getAttribute("lastActivity");
            if (!now.isBefore(end) || (last != null &&
                    !now.isBefore(last.plusSeconds(session.getMaxInactiveInterval())))) {
                session.invalidate();
                SecurityContextHolder.clearContext();
            } else if (!("GET".equals(request.getMethod()) && "/api/v1/notifications".equals(request.getRequestURI()))) {
                // Background inbox polling must never extend the idle deadline.
                session.setAttribute("lastActivity",now);
            }
        }
        chain.doFilter(request,response);
    }
}
