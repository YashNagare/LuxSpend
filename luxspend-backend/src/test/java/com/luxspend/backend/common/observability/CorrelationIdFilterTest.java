package com.luxspend.backend.common.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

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
}
