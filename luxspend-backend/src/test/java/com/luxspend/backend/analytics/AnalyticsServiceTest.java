package com.luxspend.backend.analytics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.PaymentMode;
import com.luxspend.backend.transaction.ExpenseCategoryTotal;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;

class AnalyticsServiceTest {

    @Test
    void overviewCalculatesNetSavingsAndEquivalentPreviousPeriodChange() {
        TransactionRepository repository = mock(TransactionRepository.class);
        AnalyticsService service = new AnalyticsService(repository);
        UUID userId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        LocalDate previousFrom = LocalDate.of(2025, 12, 1);
        LocalDate previousTo = LocalDate.of(2025, 12, 31);
        when(repository.sumByUserAndTypeAndTransactionDateBetween(userId, TransactionType.INCOME, from, to))
                .thenReturn(new BigDecimal("1000.00"));
        when(repository.sumByUserAndTypeAndTransactionDateBetween(userId, TransactionType.EXPENSE, from, to))
                .thenReturn(new BigDecimal("400.00"));
        when(repository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.INCOME, previousFrom, previousTo
        )).thenReturn(new BigDecimal("800.00"));
        when(repository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, previousFrom, previousTo
        )).thenReturn(new BigDecimal("500.00"));

        var response = service.overview(userId, from, to);

        assertEquals(new BigDecimal("600.00"), response.netSavings());
        assertEquals(new BigDecimal("25.00"), response.incomeChangePercent());
        assertEquals(new BigDecimal("-20.00"), response.expenseChangePercent());
        assertEquals(previousFrom, response.previousFrom());
        assertEquals(previousTo, response.previousTo());
    }

    @Test
    void zeroPreviousTotalsHaveUnavailablePercentageChange() {
        TransactionRepository repository = mock(TransactionRepository.class);
        AnalyticsService service = new AnalyticsService(repository);
        UUID userId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        when(repository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.INCOME, from, to
        )).thenReturn(BigDecimal.ZERO);
        when(repository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, from, to
        )).thenReturn(BigDecimal.ZERO);
        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(30);
        when(repository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.INCOME, previousFrom, previousTo
        )).thenReturn(BigDecimal.ZERO);
        when(repository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, previousFrom, previousTo
        )).thenReturn(BigDecimal.ZERO);

        var response = service.overview(userId, from, to);

        assertNull(response.incomeChangePercent());
        assertNull(response.expenseChangePercent());
    }

    @Test
    void cashFlowFillsMonthsWithNoActivity() {
        TransactionRepository repository = mock(TransactionRepository.class);
        AnalyticsService service = new AnalyticsService(repository);
        UUID userId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);
        TransactionRepository.MonthlyCashFlowTotal income = cashFlowTotal(
                LocalDate.of(2026, 1, 1), "INCOME", "100.00"
        );
        TransactionRepository.MonthlyCashFlowTotal expenses = cashFlowTotal(
                LocalDate.of(2026, 1, 1), "EXPENSE", "30.00"
        );
        when(repository.findMonthlyCashFlowTotals(userId, from, to)).thenReturn(List.of(income, expenses));

        var response = service.cashFlow(userId, from, to);

        assertEquals(3, response.months().size());
        assertEquals(new BigDecimal("70.00"), response.months().get(0).netSavings());
        assertEquals(BigDecimal.ZERO, response.months().get(1).income());
        assertEquals(BigDecimal.ZERO, response.months().get(1).expenses());
        assertEquals(LocalDate.of(2026, 3, 1), response.months().get(2).monthStart());
    }

    @Test
    void rejectsFutureAndInvalidAnalyticsRanges() {
        AnalyticsService service = new AnalyticsService(mock(TransactionRepository.class));

        assertThrows(
                ResponseStatusException.class,
                () -> service.overview(UUID.randomUUID(), LocalDate.now().plusDays(1), LocalDate.now().plusDays(2))
        );
        assertThrows(
                ResponseStatusException.class,
                () -> service.categories(
                        UUID.randomUUID(),
                        LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 1, 1),
                        TransactionType.EXPENSE,
                        PageRequest.of(0, 20)
                )
        );
    }

    @Test
    void breakdownEndpointsMapAndPageRepositoryTotals() {
        TransactionRepository repository = mock(TransactionRepository.class);
        AnalyticsService service = new AnalyticsService(repository);
        UUID userId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        UUID categoryId = UUID.randomUUID();
        ExpenseCategoryTotal categoryTotal = mock(ExpenseCategoryTotal.class);
        when(categoryTotal.getCategoryId()).thenReturn(categoryId);
        when(categoryTotal.getCategoryName()).thenReturn("Food");
        when(categoryTotal.getAmount()).thenReturn(new BigDecimal("45.00"));
        when(repository.findCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, from, to, PageRequest.of(0, 1)
        )).thenReturn(List.of(categoryTotal));
        when(repository.findAllCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, from, to
        )).thenReturn(List.of(categoryTotal));

        var categories = service.categories(
                userId, from, to, TransactionType.EXPENSE, PageRequest.of(0, 1)
        );

        assertEquals(1, categories.totalElements());
        assertEquals(categoryId, categories.items().getFirst().categoryId());
        assertEquals("Food", categories.items().getFirst().name());

        TransactionRepository.AccountTransactionTotal accountTotal =
                mock(TransactionRepository.AccountTransactionTotal.class);
        when(accountTotal.getAccountId()).thenReturn(UUID.randomUUID());
        when(accountTotal.getAccountName()).thenReturn("Bank");
        when(accountTotal.getType()).thenReturn(TransactionType.EXPENSE);
        when(accountTotal.getAmount()).thenReturn(new BigDecimal("20.00"));
        when(repository.findAccountTotals(userId, from, to)).thenReturn(List.of(accountTotal));
        var accounts = service.accounts(userId, from, to, PageRequest.of(0, 1));
        assertEquals("Bank", accounts.items().getFirst().name());

        TransactionRepository.PaymentModeTransactionTotal paymentTotal =
                mock(TransactionRepository.PaymentModeTransactionTotal.class);
        when(paymentTotal.getPaymentMode()).thenReturn(PaymentMode.UPI);
        when(paymentTotal.getType()).thenReturn(TransactionType.EXPENSE);
        when(paymentTotal.getAmount()).thenReturn(new BigDecimal("20.00"));
        when(repository.findPaymentModeTotals(userId, from, to)).thenReturn(List.of(paymentTotal));
        var paymentModes = service.paymentModes(userId, from, to, PageRequest.of(0, 1));
        assertEquals("UPI", paymentModes.items().getFirst().paymentMode());

        TransactionRepository.MerchantTransactionTotal merchantTotal =
                mock(TransactionRepository.MerchantTransactionTotal.class);
        when(merchantTotal.getMerchant()).thenReturn("Cafe");
        when(merchantTotal.getAmount()).thenReturn(new BigDecimal("15.00"));
        when(merchantTotal.getTransactionCount()).thenReturn(2L);
        var pageable = PageRequest.of(0, 1);
        when(repository.findMerchantTotals(userId, from, to, pageable))
                .thenReturn(new PageImpl<>(List.of(merchantTotal), pageable, 1));
        var merchants = service.merchants(userId, from, to, pageable);
        assertEquals("Cafe", merchants.items().getFirst().merchant());
        assertEquals(2L, merchants.items().getFirst().transactionCount());
        verify(repository).findAccountTotals(userId, from, to);
    }

    private static TransactionRepository.MonthlyCashFlowTotal cashFlowTotal(
            LocalDate monthStart,
            String type,
            String amount
    ) {
        TransactionRepository.MonthlyCashFlowTotal total =
                mock(TransactionRepository.MonthlyCashFlowTotal.class);
        when(total.getMonthStart()).thenReturn(monthStart);
        when(total.getType()).thenReturn(type);
        when(total.getAmount()).thenReturn(new BigDecimal(amount));
        return total;
    }
}
