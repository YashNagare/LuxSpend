package com.luxspend.backend.subscription;

import java.time.LocalDate;
import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SubscriptionScheduler {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Logger LOG = LoggerFactory.getLogger(SubscriptionScheduler.class);

    private final SubscriptionService subscriptionService;

    public SubscriptionScheduler(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
    public void generateDueOccurrences() {
        LocalDate runDate = LocalDate.now(FINANCIAL_ZONE);
        try {
            subscriptionService.generateDueOccurrences(runDate);
            LOG.info("event=scheduler.subscription.success runDate={}", runDate);
        } catch (RuntimeException exception) {
            LOG.error("event=scheduler.subscription.failure runDate={}", runDate, exception);
            throw exception;
        }
    }
}
