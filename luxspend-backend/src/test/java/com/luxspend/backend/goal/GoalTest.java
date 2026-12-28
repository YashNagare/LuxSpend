package com.luxspend.backend.goal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.luxspend.backend.user.AppUser;
import org.junit.jupiter.api.Test;

class GoalTest {

    @Test
    void updateAndArchiveMaintainGoalDataAndLifecycleTimestamps() {
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Goal goal = new Goal(owner, "Emergency", new BigDecimal("100.00"), null);

        goal.onCreate();
        Instant createdAt = goal.getCreatedAt();
        goal.update("Travel", new BigDecimal("500.00"), LocalDate.of(2027, 1, 1));
        goal.onUpdate();

        assertNotNull(createdAt);
        assertFalse(goal.getUpdatedAt().isBefore(createdAt));
        assertEquals(owner, goal.getUser());
        assertEquals("Travel", goal.getName());
        assertEquals(new BigDecimal("500.00"), goal.getTargetAmount());
        assertEquals(LocalDate.of(2027, 1, 1), goal.getTargetDate());
        assertEquals("INR", goal.getCurrency());

        Instant archivedAt = Instant.parse("2026-01-01T00:00:00Z");
        goal.archive(archivedAt);
        goal.archive(archivedAt.plusSeconds(60));

        assertEquals(archivedAt, goal.getArchivedAt());
    }
}
