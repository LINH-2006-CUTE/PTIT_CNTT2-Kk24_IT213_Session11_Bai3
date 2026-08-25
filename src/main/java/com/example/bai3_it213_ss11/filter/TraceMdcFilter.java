package com.example.bai3_it213_ss11.filter;

import io.opentelemetry.api.trace.Span;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class TraceMdcFilter extends OncePerRequestFilter {

    private static final String TRACE_ID_KEY = "trace_id";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String traceId = Span.current().getSpanContext().getTraceId();
            if (traceId != null && !traceId.isEmpty() && !traceId.equals("00000000000000000000000000000000")) {
                MDC.put(TRACE_ID_KEY, traceId);
            } else {
                MDC.put(TRACE_ID_KEY, "NO_TRACE");
            }
            filterChain.doFilter(request, response);
        } finally {
            MDC.clear();
        }
    }
}