package com.luxspend.backend.subscription;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountType;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.transaction.FinancialTransaction;
import com.luxspend.backend.transaction.PaymentMode;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.user.AppUser;
import org.junit.jupiter.api.Test;

class BillTest {

    @Test
    void occurrenceCanBeRescheduledUntilPaidAndThenArchived() {
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate dueDate = LocalDate.of(2026, 5, 1);
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("20.00"),
                BillingFrequency.MONTHLY,
                dueDate.minusMonths(1),
                dueDate.minusMonths(1)
        );
        Bill bill = new Bill(subscription, new BigDecimal("20.00"), dueDate);
        bill.onCreate();
        Instant createdAt = bill.getCreatedAt();
        LocalDate revisedDueDate = dueDate.plusDays(2);
        bill.updateFutureOccurrence(revisedDueDate, new BigDecimal("25.00"));
        bill.onUpdate();

        assertNotNull(createdAt);
        assertFalse(bill.getUpdatedAt().isBefore(createdAt));
        assertEquals(subscription, bill.getSubscription());
        assertEquals(owner, bill.getUser());
        assertEquals(revisedDueDate, bill.getDueDate());
        assertEquals(new BigDecimal("25.00"), bill.getExpectedAmount());
        assertEquals(BillStatus.UPCOMING, bill.statusOn(dueDate));

        Account account = new Account(owner, "Bank", AccountType.BANK, null, BigDecimal.ZERO);
        Category category = new Category(owner, "Bills", CategoryType.EXPENSE, null);
        FinancialTransaction payment = new FinancialTransaction(
                owner,
                account,
                category,
                TransactionType.EXPENSE,
                new BigDecimal("24.00"),
                "Internet bill",
                null,
                revisedDueDate,
                PaymentMode.UPI,
                null
        );
        bill.markPaid(payment, "request-hash");

        assertEquals(BillStatus.PAID, bill.statusOn(revisedDueDate));
        assertEquals(payment, bill.getPaymentTransaction());
        assertEquals(new BigDecimal("24.00"), bill.getPaidAmount());
        assertEquals("request-hash", bill.getPaymentRequestHash());
        assertThrows(
                IllegalStateException.class,
                () -> bill.updateFutureOccurrence(revisedDueDate.plusDays(1), new BigDecimal("30.00"))
        );
        assertThrows(IllegalStateException.class, () -> bill.markPaid(payment, "another-hash"));

        Instant archivedAt = Instant.parse("2026-05-10T00:00:00Z");
        bill.archive(archivedAt);
        bill.archive(archivedAt.plusSeconds(60));
        assertTrue(bill.isArchived());
        assertEquals(archivedAt, bill.getArchivedAt());
    }
}
