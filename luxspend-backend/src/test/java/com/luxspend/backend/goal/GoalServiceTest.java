package com.luxspend.backend.goal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.goal.dto.GoalContributionRequest;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

class GoalServiceTest {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");

    @Test
    void contributionCanOverfundAndCompletesGoalFromDerivedBalance() {
        GoalRepository goalRepository = mock(GoalRepository.class);
        GoalContributionRepository contributionRepository = mock(GoalContributionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        GoalService service = new GoalService(goalRepository, contributionRepository, userRepository, jdbcTemplate);
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Goal goal = new Goal(owner, "Emergency fund", new BigDecimal("100.00"), null);
        GoalContributionRequest request = request(
                GoalContributionType.CONTRIBUTION,
                new BigDecimal("125.00"),
                LocalDate.now(FINANCIAL_ZONE)
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<GoalService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new GoalService.IdempotencyRecord(hashRequest(goal.getId(), request), null));
        when(goalRepository.findActiveByIdAndUserIdForUpdate(goal.getId(), userId)).thenReturn(Optional.of(goal));
        when(goalRepository.findByIdAndUser_Id(goal.getId(), userId)).thenReturn(Optional.of(goal));
        when(contributionRepository.saveAndFlush(any(GoalContribution.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(contributionRepository.savedAmount(goal.getId(), userId, GoalContributionType.CONTRIBUTION))
                .thenReturn(new BigDecimal("125.00"));

        GoalService.GoalContributionResult result = service.addContribution(userId, goal.getId(), "entry-1", request);
        var goalResponse = service.get(userId, goal.getId());

        assertTrue(result.created());
        assertEquals(GoalStatus.COMPLETED, goalResponse.status());
        assertEquals(new BigDecimal("125.00"), goalResponse.savedAmount());
        assertEquals(BigDecimal.ZERO, goalResponse.remainingAmount());
        assertEquals(new BigDecimal("125.00"), goalResponse.progressPercent());
        verify(contributionRepository).saveAndFlush(any(GoalContribution.class));
    }

    @Test
    void withdrawalCannotExceedBalanceAsOfItsSelectedDate() {
        GoalRepository goalRepository = mock(GoalRepository.class);
        GoalContributionRepository contributionRepository = mock(GoalContributionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        GoalService service = new GoalService(goalRepository, contributionRepository, userRepository, jdbcTemplate);
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Goal goal = new Goal(owner, "Emergency fund", new BigDecimal("100.00"), null);
        LocalDate eventDate = LocalDate.now(FINANCIAL_ZONE);
        GoalContributionRequest request = request(
                GoalContributionType.WITHDRAWAL,
                new BigDecimal("60.00"),
                eventDate
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<GoalService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new GoalService.IdempotencyRecord(hashRequest(goal.getId(), request), null));
        when(goalRepository.findActiveByIdAndUserIdForUpdate(goal.getId(), userId)).thenReturn(Optional.of(goal));
        when(contributionRepository.savedAmountThroughDate(
                goal.getId(),
                userId,
                eventDate,
                GoalContributionType.CONTRIBUTION
        )).thenReturn(new BigDecimal("50.00"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.addContribution(userId, goal.getId(), "withdrawal-1", request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(contributionRepository, never()).saveAndFlush(any(GoalContribution.class));
    }

    @Test
    void identicalIdempotencyRetryReturnsTheOriginalContribution() {
        GoalRepository goalRepository = mock(GoalRepository.class);
        GoalContributionRepository contributionRepository = mock(GoalContributionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        GoalService service = new GoalService(goalRepository, contributionRepository, userRepository, jdbcTemplate);
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Goal goal = new Goal(owner, "Emergency fund", new BigDecimal("100.00"), null);
        GoalContributionRequest request = request(
                GoalContributionType.CONTRIBUTION,
                new BigDecimal("25.00"),
                LocalDate.now(FINANCIAL_ZONE)
        );
        GoalContribution contribution = new GoalContribution(
                goal,
                owner,
                request.type(),
                request.amount(),
                request.contributionDate(),
                request.description()
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<GoalService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new GoalService.IdempotencyRecord(hashRequest(goal.getId(), request), contribution.getId()));
        when(contributionRepository.findByIdAndGoal_IdAndUser_Id(contribution.getId(), goal.getId(), userId))
                .thenReturn(Optional.of(contribution));

        GoalService.GoalContributionResult result = service.addContribution(
                userId, goal.getId(), "entry-1", request
        );

        assertFalse(result.created());
        assertEquals(contribution.getId(), result.contribution().id());
        verifyNoInteractions(goalRepository, userRepository);
        verify(contributionRepository, never()).saveAndFlush(any(GoalContribution.class));
    }

    @Test
    void withdrawalBelowTargetReopensACompletedGoal() {
        GoalRepository goalRepository = mock(GoalRepository.class);
        GoalContributionRepository contributionRepository = mock(GoalContributionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        GoalService service = new GoalService(goalRepository, contributionRepository, userRepository, jdbcTemplate);
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Goal goal = new Goal(owner, "Emergency fund", new BigDecimal("100.00"), null);
        LocalDate eventDate = LocalDate.now(FINANCIAL_ZONE);
        GoalContributionRequest request = request(
                GoalContributionType.WITHDRAWAL,
                new BigDecimal("40.00"),
                eventDate
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<GoalService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new GoalService.IdempotencyRecord(hashRequest(goal.getId(), request), null));
        when(goalRepository.findActiveByIdAndUserIdForUpdate(goal.getId(), userId)).thenReturn(Optional.of(goal));
        when(goalRepository.findByIdAndUser_Id(goal.getId(), userId)).thenReturn(Optional.of(goal));
        when(contributionRepository.savedAmountThroughDate(
                goal.getId(),
                userId,
                eventDate,
                GoalContributionType.CONTRIBUTION
        )).thenReturn(new BigDecimal("100.00"));
        when(contributionRepository.saveAndFlush(any(GoalContribution.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(contributionRepository.savedAmount(goal.getId(), userId, GoalContributionType.CONTRIBUTION))
                .thenReturn(new BigDecimal("60.00"));

        GoalService.GoalContributionResult result = service.addContribution(userId, goal.getId(), "entry-2", request);
        var goalResponse = service.get(userId, goal.getId());

        assertTrue(result.created());
        assertEquals(GoalStatus.ACTIVE, goalResponse.status());
        assertEquals(new BigDecimal("60.00"), goalResponse.savedAmount());
    }

    @Test
    void idempotencyKeyCannotBeReusedWithDifferentContribution() {
        GoalRepository goalRepository = mock(GoalRepository.class);
        GoalContributionRepository contributionRepository = mock(GoalContributionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        GoalService service = new GoalService(goalRepository, contributionRepository, userRepository, jdbcTemplate);
        GoalContributionRequest request = request(
                GoalContributionType.CONTRIBUTION,
                new BigDecimal("25.00"),
                LocalDate.now(FINANCIAL_ZONE)
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<GoalService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new GoalService.IdempotencyRecord("0".repeat(64), null));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.addContribution(UUID.randomUUID(), UUID.randomUUID(), "entry-1", request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verifyNoInteractions(goalRepository, contributionRepository, userRepository);
    }

    private static GoalContributionRequest request(
            GoalContributionType type,
            BigDecimal amount,
            LocalDate date
    ) {
        return new GoalContributionRequest(type, amount, date, "Monthly savings");
    }

    private static String hashRequest(UUID goalId, GoalContributionRequest request) {
        String canonical = String.join("\n",
                goalId.toString(),
                request.type().name(),
                request.amount().stripTrailingZeros().toPlainString(),
                request.contributionDate().toString(),
                request.description().trim()
        );
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
