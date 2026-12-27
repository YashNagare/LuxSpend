package com.luxspend.backend.insight;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.analytics.AnalyticsService;
import com.luxspend.backend.analytics.dto.AnalyticsBreakdownResponse;
import com.luxspend.backend.insight.dto.InsightResponse;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InsightService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private final AnalyticsService analyticsService;

    public InsightService(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @Transactional(readOnly = true)
    public List<InsightResponse> getInsights(UUID userId, LocalDate from, LocalDate to) {
        var overview = analyticsService.overview(userId, from, to);
        List<InsightResponse> insights = new ArrayList<>();
        if (overview.expenses().signum() > 0) {
            BigDecimal averageDailySpend = overview.expenses().divide(
                    BigDecimal.valueOf(ChronoUnit.DAYS.between(from, to) + 1),
                    2,
                    RoundingMode.HALF_UP
            );
            insights.add(new InsightResponse(
                    "AVERAGE_DAILY_SPEND",
                    "Average daily spending",
                    "Average expense amount per day in this period.",
                    averageDailySpend,
                    null
            ));
            PageResponse<AnalyticsBreakdownResponse.CategoryItem> categories = analyticsService.categories(
                    userId,
                    from,
                    to,
                    TransactionType.EXPENSE,
                    PageRequest.of(0, 1)
            );
            if (!categories.items().isEmpty()) {
                AnalyticsBreakdownResponse.CategoryItem top = categories.items().getFirst();
                insights.add(new InsightResponse(
                        "TOP_EXPENSE_CATEGORY",
                        "Highest spending category",
                        top.name() + " has the highest recorded expenses in this period.",
                        top.amount(),
                        null
                ));
            }
            if (overview.expenseChangePercent() != null
                    && overview.expenseChangePercent().compareTo(new BigDecimal("20")) >= 0) {
                insights.add(new InsightResponse(
                        "EXPENSES_INCREASED",
                        "Expenses increased",
                        "Expenses are at least 20% higher than in the immediately preceding equivalent period.",
                        overview.expenses(),
                        overview.expenseChangePercent()
                ));
            }
        }
        if (overview.income().signum() > 0) {
            BigDecimal savingsRate = overview.netSavings().multiply(ONE_HUNDRED)
                    .divide(overview.income(), 2, RoundingMode.HALF_UP);
            insights.add(new InsightResponse(
                    "SAVINGS_RATE",
                    "Net savings rate",
                    "Net savings as a percentage of income in this period.",
                    overview.netSavings(),
                    savingsRate
            ));
        }
        return List.copyOf(insights);
    }
}
