package com.luxspend.backend.insight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.analytics.AnalyticsService;
import com.luxspend.backend.analytics.dto.AnalyticsBreakdownResponse;
import com.luxspend.backend.analytics.dto.AnalyticsOverviewResponse;
import com.luxspend.backend.insight.dto.InsightResponse;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

class InsightServiceTest {

    @Test
    void returnsExplainablePeriodInsightsFromAnalyticsAggregates() {
        AnalyticsService analytics = mock(AnalyticsService.class);
        InsightService service = new InsightService(analytics);
        UUID userId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        when(analytics.overview(userId, from, to)).thenReturn(new AnalyticsOverviewResponse(
                from,
                to,
                "INR",
                new BigDecimal("1000.00"),
                new BigDecimal("620.00"),
                new BigDecimal("380.00"),
                LocalDate.of(2025, 12, 1),
                LocalDate.of(2025, 12, 31),
                new BigDecimal("800.00"),
                new BigDecimal("500.00"),
                new BigDecimal("25.00"),
                new BigDecimal("24.00")
        ));
        when(analytics.categories(eq(userId), eq(from), eq(to), eq(TransactionType.EXPENSE), any(Pageable.class)))
                .thenReturn(new PageResponse<>(
                        List.of(new AnalyticsBreakdownResponse.CategoryItem(
                                UUID.randomUUID(), "Food", TransactionType.EXPENSE, new BigDecimal("350.00")
                        )),
                        0, 1, 1, 1
                ));

        List<InsightResponse> insights = service.getInsights(userId, from, to);

        assertEquals(4, insights.size());
        assertEquals("AVERAGE_DAILY_SPEND", insights.get(0).code());
        assertEquals("TOP_EXPENSE_CATEGORY", insights.get(1).code());
        assertEquals("EXPENSES_INCREASED", insights.get(2).code());
        assertEquals("SAVINGS_RATE", insights.get(3).code());
    }
}
