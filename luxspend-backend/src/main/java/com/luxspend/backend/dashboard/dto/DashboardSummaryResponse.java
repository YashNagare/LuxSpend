package com.luxspend.backend.dashboard.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.account.dto.AccountResponse;
import com.luxspend.backend.dashboard.DashboardActivityType;
import com.luxspend.backend.goal.dto.GoalResponse;
import com.luxspend.backend.investment.dto.InvestmentSummaryResponse;
import com.luxspend.backend.subscription.dto.SubscriptionDashboardSummary;
import com.luxspend.backend.transaction.PaymentMode;

public record DashboardSummaryResponse(
        Period period,
        String currency,
        BigDecimal totalBalance,
        List<AccountResponse> accountBalances,
        ExpenseComparison monthlyExpenses,
        List<MonthlyExpenseTrendPoint> monthlyExpenseTrend,
        List<CategorySpending> topCategories,
        List<RecentActivity> recentActivities,
        InvestmentSummaryResponse investmentSummary,
        List<GoalResponse> goals,
        SubscriptionDashboardSummary subscriptions
) {

    public record Period(LocalDate from, LocalDate to) {
    }

    public record ExpenseComparison(
            Period currentPeriod,
            Period previousPeriod,
            BigDecimal currentAmount,
            BigDecimal previousAmount,
            BigDecimal changePercent
    ) {
    }

    public record CategorySpending(
            UUID categoryId,
            String categoryName,
            BigDecimal amount,
            BigDecimal percentage
    ) {
    }

    public record MonthlyExpenseTrendPoint(LocalDate monthStart, BigDecimal amount) {
    }

    public record RecentActivity(
            UUID id,
            DashboardActivityType type,
            BigDecimal amount,
            String currency,
            String description,
            String merchant,
            LocalDate date,
            UUID accountId,
            UUID categoryId,
            String categoryName,
            PaymentMode paymentMode,
            UUID sourceAccountId,
            UUID destinationAccountId,
            Instant createdAt
    ) {
    }
}
