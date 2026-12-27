package com.luxspend.backend.card;

import java.time.LocalDate;
import java.time.YearMonth;

public final class CardDueDate {

    private CardDueDate() {
    }

    public static LocalDate nextDueDate(int dueDayOfMonth, LocalDate today) {
        YearMonth currentMonth = YearMonth.from(today);
        LocalDate dueDate = dueDateInMonth(dueDayOfMonth, currentMonth);
        if (dueDate.isBefore(today)) {
            dueDate = dueDateInMonth(dueDayOfMonth, currentMonth.plusMonths(1));
        }
        return dueDate;
    }

    private static LocalDate dueDateInMonth(int dueDayOfMonth, YearMonth month) {
        return month.atDay(Math.min(dueDayOfMonth, month.lengthOfMonth()));
    }
}
