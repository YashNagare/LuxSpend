package com.luxspend.backend.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountType;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.user.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class FinancialTransactionTest {

    @Test
    void updateAndArchiveMaintainTransactionStateAndLifecycleTimestamps() {
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account originalAccount = new Account(owner, "Bank", AccountType.BANK, null, BigDecimal.ZERO);
        Account updatedAccount = new Account(owner, "Cash", AccountType.CASH, null, BigDecimal.ZERO);
        Category originalCategory = new Category(owner, "Food", CategoryType.EXPENSE, null);
        Category updatedCategory = new Category(owner, "Travel", CategoryType.EXPENSE, null);
        FinancialTransaction transaction = new FinancialTransaction(
                owner,
                originalAccount,
                originalCategory,
                TransactionType.EXPENSE,
                new BigDecimal("10.00"),
                "Lunch",
                "Cafe",
                LocalDate.of(2026, 1, 1),
                PaymentMode.CARD,
                "with team"
        );

        transaction.onCreate();
        Instant createdAt = transaction.getCreatedAt();
        transaction.update(
                updatedAccount,
                updatedCategory,
                TransactionType.INCOME,
                new BigDecimal("25.00"),
                "Refund",
                "Store",
                LocalDate.of(2026, 1, 2),
                PaymentMode.UPI,
                "returned item"
        );
        transaction.onUpdate();
        Instant updatedAt = (Instant) ReflectionTestUtils.getField(transaction, "updatedAt");

        assertNotNull(createdAt);
        assertFalse(updatedAt.isBefore(createdAt));
        assertEquals(owner, transaction.getUser());
        assertEquals(updatedAccount, transaction.getAccount());
        assertEquals(updatedCategory, transaction.getCategory());
        assertEquals(TransactionType.INCOME, transaction.getType());
        assertEquals(new BigDecimal("25.00"), transaction.getAmount());
        assertEquals("Refund", transaction.getDescription());
        assertEquals("Store", transaction.getMerchant());
        assertEquals(LocalDate.of(2026, 1, 2), transaction.getTransactionDate());
        assertEquals(PaymentMode.UPI, transaction.getPaymentMode());
        assertEquals("returned item", transaction.getNotes());
        assertEquals("INR", transaction.getCurrency());
        assertFalse(transaction.isArchived());

        Instant archivedAt = Instant.parse("2026-01-03T00:00:00Z");
        transaction.archive(archivedAt);
        transaction.archive(archivedAt.plusSeconds(60));

        assertTrue(transaction.isArchived());
        assertEquals(archivedAt, transaction.getArchivedAt());
    }
}
