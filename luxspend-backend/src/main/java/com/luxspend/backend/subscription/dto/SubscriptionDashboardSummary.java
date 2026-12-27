package com.luxspend.backend.subscription.dto;

import java.math.BigDecimal;
import java.util.List;

public record SubscriptionDashboardSummary(
        long activeCount,
        BigDecimal estimatedMonthlyCost,
        List<BillResponse> upcomingBills
) {
}
