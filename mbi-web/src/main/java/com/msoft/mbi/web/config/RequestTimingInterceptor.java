package com.msoft.mbi.web.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;

/**
 * Logs the duration of each HTTP request for operational observability and
 * basic benchmarking. Does not modify requests or responses.
 */
@Log4j2
@Component
public class RequestTimingInterceptor implements HandlerInterceptor {

    private static final String START_TIME = "mbi.requestStartTime";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_TIME, Instant.now());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Instant start = (Instant) request.getAttribute(START_TIME);
        if (start == null) return;
        long ms = java.time.Duration.between(start, Instant.now()).toMillis();
        String uri = request.getRequestURI();
        int status = response.getStatus();
        log.info("HTTP {} {} {} {}ms", request.getMethod(), uri, status, ms);
    }
}
