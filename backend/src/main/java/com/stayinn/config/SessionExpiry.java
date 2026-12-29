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
        if (session != null && session.getAttribute("absoluteExpiry") instanceof Instant end &&
                !clock.instant().isBefore(end)) {
            session.invalidate();
            SecurityContextHolder.clearContext();
        }
        chain.doFilter(request,response);
    }
}
