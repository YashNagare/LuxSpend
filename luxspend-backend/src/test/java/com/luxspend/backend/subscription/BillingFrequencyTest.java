package com.luxspend.backend.subscription;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BillingFrequencyTest {

    @Test
    void monthlyRecurrenceReturnsToTheOriginalDayAfterMonthEndClamping() {
        LocalDate anchor = LocalDate.of(2025, 1, 31);

        assertEquals(LocalDate.of(2025, 2, 28), BillingFrequency.MONTHLY.nextAfter(anchor, anchor));
        assertEquals(LocalDate.of(2025, 2, 28), BillingFrequency.MONTHLY.nextAfter(
                anchor,
                LocalDate.of(2025, 2, 15)
        ));
        assertEquals(LocalDate.of(2025, 3, 31), BillingFrequency.MONTHLY.nextAfter(
                anchor,
                LocalDate.of(2025, 2, 28)
        ));
    }

    @Test
    void quarterlyRecurrenceAlsoPreservesItsOriginalDay() {
        LocalDate anchor = LocalDate.of(2025, 1, 31);

        assertEquals(LocalDate.of(2025, 4, 30), BillingFrequency.QUARTERLY.nextAfter(anchor, anchor));
        assertEquals(LocalDate.of(2025, 7, 31), BillingFrequency.QUARTERLY.nextAfter(
                anchor,
                LocalDate.of(2025, 4, 30)
        ));
    }
}
