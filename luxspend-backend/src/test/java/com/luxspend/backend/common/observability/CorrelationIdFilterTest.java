package com.luxspend.backend.common.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    @Test
    void acceptsAValidSuppliedCorrelationId() {
        assertEquals("client-request_123", CorrelationIdFilter.resolveCorrelationId("client-request_123"));
    }

    @Test
    void rejectsInvalidSuppliedCorrelationIds() {
        assertNotEquals("bad id", CorrelationIdFilter.resolveCorrelationId("bad id"));
    }

    @Test
    void generatesAValidCorrelationIdForMissingInput() {
        assertTrue(CorrelationIdFilter.resolveCorrelationId(null).matches(
                "[A-Za-z0-9_-]{1,64}"
        ));
    }

    @Test
    void filterPropagatesRequestIdAndAddsStructuredRequestContext() throws Exception {
        CorrelationIdFilter filter = new CorrelationIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/accounts");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(CorrelationIdFilter.HEADER_NAME, "request-123");
        FilterChain chain = (servletRequest, servletResponse) -> {
            assertEquals("request-123", MDC.get(CorrelationIdFilter.MDC_KEY));
            assertEquals("POST", MDC.get("httpMethod"));
            assertEquals("/api/v1/accounts", MDC.get("httpPath"));
            ((MockHttpServletResponse) servletResponse).setStatus(201);
        };

        filter.doFilter(request, response, chain);

        assertEquals("request-123", response.getHeader(CorrelationIdFilter.HEADER_NAME));
        assertEquals(201, response.getStatus());
        assertTrue(MDC.getCopyOfContextMap() == null || MDC.getCopyOfContextMap().isEmpty());
    }

    @Test
    void filterReplacesInvalidClientRequestIds() throws Exception {
        CorrelationIdFilter filter = new CorrelationIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/accounts");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(CorrelationIdFilter.HEADER_NAME, "invalid id");

        filter.doFilter(request, response, (servletRequest, servletResponse) -> { });

        String responseId = response.getHeader(CorrelationIdFilter.HEADER_NAME);
        assertNotNull(responseId);
        assertNotEquals("invalid id", responseId);
        assertTrue(responseId.matches("[A-Za-z0-9_-]{1,64}"));
    }

    @Test
    void filterLogsAndRethrowsIoFailuresAndStillClearsRequestContext() {
        CorrelationIdFilter filter = new CorrelationIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/accounts");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThrows(
                IOException.class,
                () -> filter.doFilter(request, response, (servletRequest, servletResponse) -> {
                    throw new IOException("downstream failure");
                })
        );
        assertTrue(MDC.getCopyOfContextMap() == null || MDC.getCopyOfContextMap().isEmpty());
    }

    @Test
    void filterRethrowsServletFailures() {
        CorrelationIdFilter filter = new CorrelationIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/accounts");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThrows(
                ServletException.class,
                () -> filter.doFilter(request, response, (servletRequest, servletResponse) -> {
                    throw new ServletException("downstream failure");
                })
        );
    }
}
