package com.luxspend.backend.subscription;

import com.luxspend.backend.user.AppUser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BillStatusTest {

    @Test
    void unpaidStatusFollowsTheDueDate() {
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate dueDate = LocalDate.of(2025, 6, 15);
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("50.00"),
                BillingFrequency.MONTHLY,
                dueDate,
                dueDate
        );
        Bill bill = new Bill(subscription, new BigDecimal("50.00"), dueDate);

        assertEquals(BillStatus.UPCOMING, bill.statusOn(dueDate.minusDays(1)));
        assertEquals(BillStatus.PENDING, bill.statusOn(dueDate));
        assertEquals(BillStatus.OVERDUE, bill.statusOn(dueDate.plusDays(1)));
    }
}
