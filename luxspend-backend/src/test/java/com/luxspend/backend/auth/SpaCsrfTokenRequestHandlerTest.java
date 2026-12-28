package com.luxspend.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;

class SpaCsrfTokenRequestHandlerTest {

    private final SpaCsrfTokenRequestHandler handler = new SpaCsrfTokenRequestHandler();

    @Test
    void handleExposesDeferredTokenForSpaCookieFlow() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        CsrfToken token = token();

        handler.handle(request, response, () -> token);

        assertNotNull(request.getAttribute(CsrfToken.class.getName()));
        assertNotNull(request.getAttribute("_csrf"));
    }

    @Test
    void headerValueUsesPlainHandlerWhileMissingHeaderUsesXorHandler() {
        MockHttpServletRequest requestWithHeader = new MockHttpServletRequest();
        requestWithHeader.addHeader("X-XSRF-TOKEN", "plain-token");

        assertEquals("plain-token", handler.resolveCsrfTokenValue(requestWithHeader, token()));

        HttpServletRequest requestWithoutHeader = new MockHttpServletRequest();
        assertNull(handler.resolveCsrfTokenValue(requestWithoutHeader, token()));
    }

    private static CsrfToken token() {
        CsrfToken token = mock(CsrfToken.class);
        when(token.getHeaderName()).thenReturn("X-XSRF-TOKEN");
        when(token.getParameterName()).thenReturn("_csrf");
        when(token.getToken()).thenReturn("csrf-token");
        return token;
    }
}
