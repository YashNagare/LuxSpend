package com.luxspend.backend.subscription;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public enum BillingFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    QUARTERLY,
    HALF_YEARLY,
    YEARLY;

    public LocalDate nextAfter(LocalDate anchorDate, LocalDate currentDate) {
        return switch (this) {
            case DAILY -> nextDayBased(anchorDate, currentDate, 1);
            case WEEKLY -> nextDayBased(anchorDate, currentDate, 7);
            case MONTHLY -> nextMonthBased(anchorDate, currentDate, 1);
            case QUARTERLY -> nextMonthBased(anchorDate, currentDate, 3);
            case HALF_YEARLY -> nextMonthBased(anchorDate, currentDate, 6);
            case YEARLY -> nextMonthBased(anchorDate, currentDate, 12);
        };
    }

    public LocalDate firstAfter(LocalDate anchorDate, LocalDate date) {
        return anchorDate.isAfter(date) ? anchorDate : nextAfter(anchorDate, date);
    }

    private static LocalDate nextDayBased(LocalDate anchorDate, LocalDate currentDate, int intervalDays) {
        long elapsedDays = ChronoUnit.DAYS.between(anchorDate, currentDate);
        long nextIndex = Math.floorDiv(elapsedDays, intervalDays) + 1;
        return anchorDate.plusDays(nextIndex * intervalDays);
    }

    private static LocalDate nextMonthBased(LocalDate anchorDate, LocalDate currentDate, int intervalMonths) {
        long elapsedMonths = ChronoUnit.MONTHS.between(
                anchorDate.withDayOfMonth(1),
                currentDate.withDayOfMonth(1)
        );
        long intervalIndex = Math.floorDiv(elapsedMonths, intervalMonths);
        LocalDate candidate = anchorDate.plusMonths(intervalIndex * intervalMonths);
        return candidate.isAfter(currentDate)
                ? candidate
                : anchorDate.plusMonths((intervalIndex + 1) * intervalMonths);
    }
}
