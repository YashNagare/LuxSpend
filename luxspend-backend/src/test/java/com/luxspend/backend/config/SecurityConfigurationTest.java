package com.luxspend.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SecurityConfigurationTest {

    private final SecurityConfiguration securityConfiguration = new SecurityConfiguration();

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
}
