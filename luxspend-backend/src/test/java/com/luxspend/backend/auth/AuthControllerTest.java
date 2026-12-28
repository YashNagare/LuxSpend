package com.luxspend.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.auth.dto.AuthResponse;
import com.luxspend.backend.auth.dto.ChangePasswordRequest;
import com.luxspend.backend.auth.dto.RegisterRequest;
import com.luxspend.backend.auth.dto.UpdateProfileRequest;
import com.luxspend.backend.auth.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.server.ResponseStatusException;

class AuthControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void registrationSetsSecureHttpOnlyRefreshCookie() {
        AuthService authService = mock(AuthService.class);
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.refreshCookieSecure()).thenReturn(true);
        when(properties.refreshCookieSameSite()).thenReturn("Strict");
        AuthResponse authResponse = mock(AuthResponse.class);
        AuthService.IssuedSession session = new AuthService.IssuedSession(
                authResponse,
                "opaque-refresh-token",
                Instant.now().plusSeconds(3600)
        );
        when(authService.register(any())).thenReturn(session);

        var response = new AuthController(authService, properties).register(null);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(authResponse, response.getBody());
        String cookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
        assertTrue(cookie.contains("SameSite=Strict"));
        assertTrue(cookie.contains("Path=/api/v1/auth"));
    }

    @Test
    void refreshRejectsMissingAndInvalidSessions() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService, mock(AuthProperties.class));

        assertEquals(HttpStatus.UNAUTHORIZED, org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class,
                () -> controller.refresh(null)
        ).getStatusCode());
        when(authService.refresh("bad-token")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.UNAUTHORIZED, org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class,
                () -> controller.refresh("bad-token")
        ).getStatusCode());
    }

    @Test
    void logoutClearsRefreshCookieAndDelegatesRevocation() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService, mock(AuthProperties.class));

        var response = controller.logout("refresh-token");

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));
        verify(authService).logout("refresh-token");
    }

    @Test
    void profileAndPasswordEndpointsUseAuthenticatedSubject() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(authService, mock(AuthProperties.class));
        UserResponse profile = mock(UserResponse.class);
        when(authService.getProfile(USER_ID)).thenReturn(profile);
        when(authService.updateProfile(eq(USER_ID), any())).thenReturn(profile);

        assertEquals(profile, controller.getProfile(JWT));
        assertEquals(profile, controller.updateProfile(JWT, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.changePassword(JWT, mock(ChangePasswordRequest.class))
                .getStatusCode());
        verify(authService).changePassword(eq(USER_ID), any(ChangePasswordRequest.class));
    }

    @Test
    void csrfEndpointForcesTokenCreation() {
        CsrfToken csrfToken = mock(CsrfToken.class);

        assertEquals(HttpStatus.NO_CONTENT,
                new AuthController(mock(AuthService.class), mock(AuthProperties.class)).csrf(csrfToken)
                        .getStatusCode());
        verify(csrfToken).getToken();
    }
}
