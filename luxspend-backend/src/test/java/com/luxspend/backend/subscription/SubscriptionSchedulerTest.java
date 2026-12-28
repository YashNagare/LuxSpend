package com.luxspend.backend.subscription;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class SubscriptionSchedulerTest {

    @Test
    void schedulerGeneratesOccurrencesForTheFinancialDate() {
        SubscriptionService service = mock(SubscriptionService.class);

        new SubscriptionScheduler(service).generateDueOccurrences();

        verify(service).generateDueOccurrences(any(LocalDate.class));
    }

    @Test
    void schedulerPropagatesFailuresAfterLoggingThem() {
        SubscriptionService service = mock(SubscriptionService.class);
        RuntimeException failure = new IllegalStateException("repository unavailable");
        doThrow(failure).when(service).generateDueOccurrences(any(LocalDate.class));

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> new SubscriptionScheduler(service).generateDueOccurrences()
        );

        assertSame(failure, thrown);
    }
}
