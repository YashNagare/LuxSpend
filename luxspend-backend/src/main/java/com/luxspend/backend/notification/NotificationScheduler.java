package com.luxspend.backend.notification;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationScheduler {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");

    private final NotificationService notificationService;

    public NotificationScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 15 0 * * *", zone = "Asia/Kolkata")
    public void generateDueReminders() {
        notificationService.generateDueReminders(LocalDate.now(FINANCIAL_ZONE));
    }
}
