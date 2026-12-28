package com.luxspend.backend.common.observability;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Correlation-ID";
    public static final String MDC_KEY = "correlationId";

    private static final Logger LOG = LoggerFactory.getLogger(CorrelationIdFilter.class);
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String correlationId = resolveCorrelationId(request.getHeader(HEADER_NAME));
        MDC.put(MDC_KEY, correlationId);
        MDC.put("httpMethod", request.getMethod());
        MDC.put("httpPath", request.getRequestURI());
        response.setHeader(HEADER_NAME, correlationId);

        long startTime = System.nanoTime();
        int status = 500;
        try {
            filterChain.doFilter(request, response);
            status = response.getStatus();
        } catch (ServletException | IOException exception) {
            MDC.put("httpStatus", String.valueOf(status));
            LOG.error("HTTP request failed before a response status was available", exception);
            throw exception;
        } catch (RuntimeException exception) {
            MDC.put("httpStatus", String.valueOf(status));
            LOG.error("HTTP request failed before a response status was available", exception);
            throw exception;
        } finally {
            long durationMillis = (System.nanoTime() - startTime) / 1_000_000;
            MDC.put("httpStatus", String.valueOf(status));
            MDC.put("durationMs", String.valueOf(durationMillis));
            if (!isActuatorRequest(request) && status >= 500) {
                LOG.error("HTTP request completed");
            } else if (!isActuatorRequest(request) && status >= 400) {
                LOG.warn("HTTP request completed");
            } else if (!isActuatorRequest(request)) {
                LOG.info(
                        "HTTP request completed"
                );
            }
            MDC.clear();
        }
    }

    static String resolveCorrelationId(String suppliedId) {
        if (suppliedId != null && VALID_ID.matcher(suppliedId).matches()) {
            return suppliedId;
        }
        return UUID.randomUUID().toString();
    }

    private static boolean isActuatorRequest(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator");
    }
}
