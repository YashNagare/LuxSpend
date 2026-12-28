package com.luxspend.backend.notification;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class NotificationSchedulerTest {

    @Test
    void schedulerGeneratesRemindersForTheFinancialDate() {
        NotificationService service = mock(NotificationService.class);

        new NotificationScheduler(service).generateDueReminders();

        verify(service).generateDueReminders(any(LocalDate.class));
    }

    @Test
    void schedulerPropagatesFailuresAfterLoggingThem() {
        NotificationService service = mock(NotificationService.class);
        RuntimeException failure = new IllegalStateException("repository unavailable");
        doThrow(failure).when(service).generateDueReminders(any(LocalDate.class));

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> new NotificationScheduler(service).generateDueReminders()
        );

        org.junit.jupiter.api.Assertions.assertSame(failure, thrown);
    }
}
