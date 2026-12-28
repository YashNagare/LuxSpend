package com.luxspend.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import com.luxspend.backend.auth.AuthProperties;
import com.luxspend.backend.auth.TokenService;
import com.luxspend.backend.user.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

class SecurityConfigurationTest {

    private final SecurityConfiguration securityConfiguration = new SecurityConfiguration();
    private static final String SIGNING_SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void jwtDecoderRejectsInvalidBase64Secret() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> securityConfiguration.jwtDecoder("not-base64!", "luxspend")
        );

        assertEquals("JWT_SECRET must be valid Base64.", exception.getMessage());
    }

    @Test
    void jwtDecoderRejectsSecretShorterThanThirtyTwoBytes() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> securityConfiguration.jwtDecoder("c2hvcnQ=", "luxspend")
        );

        assertEquals("JWT_SECRET must decode to at least 32 bytes.", exception.getMessage());
    }

    @Test
    void jwtDecoderAcceptsTokensFromTheConfiguredIssuer() {
        AuthProperties properties = new AuthProperties(
                Duration.ofMinutes(15),
                Duration.ofDays(30),
                "Lax",
                true
        );
        TokenService tokenService = new TokenService(SIGNING_SECRET, "luxspend", properties);
        AppUser user = new AppUser("user@example.test", "User", "password-hash");

        Jwt jwt = securityConfiguration.jwtDecoder(SIGNING_SECRET, "luxspend")
                .decode(tokenService.createAccessToken(user));

        assertEquals(user.getId().toString(), jwt.getSubject());
        assertEquals("luxspend", jwt.getClaimAsString("iss"));
        assertTrue(jwt.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void jwtDecoderRejectsTokensFromAnotherIssuer() {
        AuthProperties properties = new AuthProperties(
                Duration.ofMinutes(15),
                Duration.ofDays(30),
                "Lax",
                true
        );
        TokenService tokenService = new TokenService(SIGNING_SECRET, "other-issuer", properties);
        AppUser user = new AppUser("user@example.test", "User", "password-hash");

        assertThrows(
                JwtException.class,
                () -> securityConfiguration.jwtDecoder(SIGNING_SECRET, "luxspend")
                        .decode(tokenService.createAccessToken(user))
        );
    }

    @Test
    void corsConfigurationRestrictsOriginsAndExposesCorrelationHeader() {
        CorsConfigurationSource source = securityConfiguration.corsConfigurationSource("https://app.example.test");
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest("GET", "/api/v1/accounts"));

        assertEquals(java.util.List.of("https://app.example.test"), cors.getAllowedOrigins());
        assertTrue(cors.getAllowedHeaders().contains("X-Correlation-ID"));
        assertEquals(java.util.List.of("X-Correlation-ID"), cors.getExposedHeaders());
        assertTrue(cors.getAllowCredentials());
        assertFalse(cors.getAllowedOrigins().contains("*"));
    }

    @Test
    void passwordEncoderUsesOneWayPasswordHashing() {
        PasswordEncoder encoder = securityConfiguration.passwordEncoder();

        String encoded = encoder.encode("a-long-password");

        assertTrue(encoded.startsWith("$2"));
        assertTrue(encoder.matches("a-long-password", encoded));
        assertFalse(encoder.matches("another-password", encoded));
    }
}
