package com.luxspend.backend.subscription;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SubscriptionScheduler {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");

    private final SubscriptionService subscriptionService;

    public SubscriptionScheduler(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
    public void generateDueOccurrences() {
        subscriptionService.generateDueOccurrences(LocalDate.now(FINANCIAL_ZONE));
    }
}
