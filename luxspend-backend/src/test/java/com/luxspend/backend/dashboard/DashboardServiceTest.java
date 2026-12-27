package com.luxspend.backend.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountService;
import com.luxspend.backend.account.AccountType;
import com.luxspend.backend.account.dto.AccountResponse;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse;
import com.luxspend.backend.goal.GoalService;
import com.luxspend.backend.goal.dto.GoalResponse;
import com.luxspend.backend.investment.InvestmentService;
import com.luxspend.backend.investment.dto.InvestmentSummaryResponse;
import com.luxspend.backend.subscription.SubscriptionService;
import com.luxspend.backend.subscription.dto.SubscriptionDashboardSummary;
import com.luxspend.backend.transaction.ExpenseCategoryTotal;
import com.luxspend.backend.transaction.FinancialTransaction;
import com.luxspend.backend.transaction.PaymentMode;
import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.transfer.Transfer;
import com.luxspend.backend.transfer.TransferRepository;
import com.luxspend.backend.user.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class DashboardServiceTest {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");

    @Test
    void summaryUsesCalendarMonthToDateAndIncludesTransferActivity() {
        AccountService accountService = mock(AccountService.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        TransferRepository transferRepository = mock(TransferRepository.class);
        InvestmentService investmentService = mock(InvestmentService.class);
        GoalService goalService = mock(GoalService.class);
        SubscriptionService subscriptionService = mock(SubscriptionService.class);
        DashboardService service = new DashboardService(
                accountService,
                transactionRepository,
                transferRepository,
                investmentService,
                goalService,
                subscriptionService
        );
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.now(FINANCIAL_ZONE);
        LocalDate currentFrom = today.withDayOfMonth(1);
        LocalDate previousTo = today.minusMonths(1);
        LocalDate previousFrom = previousTo.withDayOfMonth(1);
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account source = new Account(owner, "Source", AccountType.BANK, null, BigDecimal.ZERO);
        Account destination = new Account(owner, "Destination", AccountType.CASH, null, BigDecimal.ZERO);
        Transfer transfer = new Transfer(
                owner,
                source,
                destination,
                new BigDecimal("25.00"),
                today,
                "Move funds"
        );
        Category expenseCategory = new Category(owner, "Food", CategoryType.EXPENSE, null);
        FinancialTransaction recentExpense = new FinancialTransaction(
                owner,
                source,
                expenseCategory,
                TransactionType.EXPENSE,
                new BigDecimal("8.00"),
                "Lunch",
                "Cafe",
                today,
                PaymentMode.UPI,
                null
        );
        ReflectionTestUtils.setField(recentExpense, "createdAt", Instant.parse("2025-01-02T12:00:00Z"));
        ReflectionTestUtils.setField(transfer, "createdAt", Instant.parse("2025-01-02T11:00:00Z"));
        AccountResponse account = new AccountResponse(
                UUID.randomUUID(),
                "Main account",
                AccountType.BANK,
                null,
                BigDecimal.ZERO,
                new BigDecimal("125.00"),
                "INR",
                null,
                null
        );
        ExpenseCategoryTotal categoryTotal = mock(ExpenseCategoryTotal.class);
        when(accountService.list(userId, false)).thenReturn(List.of(account));
        when(transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, currentFrom, today
        )).thenReturn(new BigDecimal("100.00"));
        when(transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, previousFrom, previousTo
        )).thenReturn(BigDecimal.ZERO);
        LocalDate trendFrom = today.minusMonths(5).withDayOfMonth(1);
        when(transactionRepository.findMonthlyExpenseTotals(userId, trendFrom, today)).thenReturn(List.of());
        when(transactionRepository.findCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                eq(userId),
                eq(TransactionType.EXPENSE),
                eq(currentFrom),
                eq(today),
                eq(PageRequest.of(0, 5))
        )).thenReturn(List.of(categoryTotal));
        when(categoryTotal.getCategoryId()).thenReturn(UUID.randomUUID());
        when(categoryTotal.getCategoryName()).thenReturn("Food");
        when(categoryTotal.getAmount()).thenReturn(new BigDecimal("30.00"));
        when(transactionRepository
                .findTop5ByUser_IdAndArchivedAtIsNullOrderByTransactionDateDescCreatedAtDesc(userId))
                .thenReturn(List.of(recentExpense));
        when(transferRepository
                .findTop5ByUser_IdAndArchivedAtIsNullOrderByTransferDateDescCreatedAtDesc(userId))
                .thenReturn(List.of(transfer));
        when(investmentService.summary(userId)).thenReturn(new InvestmentSummaryResponse(
                "INR", 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, List.of()
        ));
        when(goalService.list(eq(userId), eq(false), any(Pageable.class)))
                .thenReturn(new PageResponse<GoalResponse>(List.of(), 0, 5, 0, 0));
        when(subscriptionService.dashboardSummary(userId)).thenReturn(
                new SubscriptionDashboardSummary(0, BigDecimal.ZERO, List.of())
        );

        DashboardSummaryResponse response = service.summary(userId);

        assertEquals(new DashboardSummaryResponse.Period(currentFrom, today), response.period());
        assertEquals(new BigDecimal("125.00"), response.totalBalance());
        assertEquals(new BigDecimal("100.00"), response.monthlyExpenses().currentAmount());
        assertEquals(new BigDecimal("0"), response.monthlyExpenses().previousAmount());
        assertNull(response.monthlyExpenses().changePercent());
        assertEquals(new DashboardSummaryResponse.Period(previousFrom, previousTo),
                response.monthlyExpenses().previousPeriod());
        assertEquals(new BigDecimal("30.00"), response.topCategories().getFirst().amount());
        assertEquals(new BigDecimal("30.00"), response.topCategories().getFirst().percentage());
        assertEquals(6, response.monthlyExpenseTrend().size());
        assertEquals(today.withDayOfMonth(1), response.monthlyExpenseTrend().getLast().monthStart());
        assertEquals(BigDecimal.ZERO, response.monthlyExpenseTrend().getLast().amount());
        assertEquals(BigDecimal.ZERO, response.investmentSummary().currentValue());
        assertTrue(response.goals().isEmpty());
        assertEquals(BigDecimal.ZERO, response.subscriptions().estimatedMonthlyCost());
        assertEquals(DashboardActivityType.EXPENSE, response.recentActivities().getFirst().type());
        assertEquals(DashboardActivityType.TRANSFER, response.recentActivities().get(1).type());
        assertEquals(source.getId(), response.recentActivities().get(1).sourceAccountId());
        assertEquals(destination.getId(), response.recentActivities().get(1).destinationAccountId());
    }

    @Test
    void expenseChangeIsCalculatedAgainstPreviousPeriodWhenItIsNonzero() {
        AccountService accountService = mock(AccountService.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        TransferRepository transferRepository = mock(TransferRepository.class);
        InvestmentService investmentService = mock(InvestmentService.class);
        GoalService goalService = mock(GoalService.class);
        SubscriptionService subscriptionService = mock(SubscriptionService.class);
        DashboardService service = new DashboardService(
                accountService,
                transactionRepository,
                transferRepository,
                investmentService,
                goalService,
                subscriptionService
        );
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.now(FINANCIAL_ZONE);
        LocalDate currentFrom = today.withDayOfMonth(1);
        LocalDate previousTo = today.minusMonths(1);
        LocalDate previousFrom = previousTo.withDayOfMonth(1);
        when(accountService.list(userId, false)).thenReturn(List.of());
        when(transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, currentFrom, today
        )).thenReturn(new BigDecimal("60.00"));
        when(transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, previousFrom, previousTo
        )).thenReturn(new BigDecimal("40.00"));
        when(transactionRepository.findMonthlyExpenseTotals(
                userId,
                today.minusMonths(5).withDayOfMonth(1),
                today
        )).thenReturn(List.of());
        when(transactionRepository.findCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                eq(userId),
                eq(TransactionType.EXPENSE),
                eq(currentFrom),
                eq(today),
                eq(PageRequest.of(0, 5))
        )).thenReturn(List.of());
        when(transactionRepository
                .findTop5ByUser_IdAndArchivedAtIsNullOrderByTransactionDateDescCreatedAtDesc(userId))
                .thenReturn(List.of());
        when(transferRepository
                .findTop5ByUser_IdAndArchivedAtIsNullOrderByTransferDateDescCreatedAtDesc(userId))
                .thenReturn(List.of());
        when(investmentService.summary(userId)).thenReturn(new InvestmentSummaryResponse(
                "INR", 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, List.of()
        ));
        when(goalService.list(eq(userId), eq(false), any(Pageable.class)))
                .thenReturn(new PageResponse<GoalResponse>(List.of(), 0, 5, 0, 0));
        when(subscriptionService.dashboardSummary(userId)).thenReturn(
                new SubscriptionDashboardSummary(0, BigDecimal.ZERO, List.of())
        );

        DashboardSummaryResponse response = service.summary(userId);

        assertEquals(new BigDecimal("50.00"), response.monthlyExpenses().changePercent());
    }
}
