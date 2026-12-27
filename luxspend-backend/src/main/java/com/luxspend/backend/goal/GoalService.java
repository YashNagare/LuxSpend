package com.luxspend.backend.goal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.goal.dto.CreateGoalRequest;
import com.luxspend.backend.goal.dto.GoalContributionRequest;
import com.luxspend.backend.goal.dto.GoalContributionResponse;
import com.luxspend.backend.goal.dto.GoalResponse;
import com.luxspend.backend.goal.dto.UpdateGoalRequest;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GoalService {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal PERCENTAGE_MULTIPLIER = new BigDecimal("100");
    private static final Set<String> GOAL_SORT_FIELDS = Set.of("name", "targetDate", "targetAmount", "createdAt");
    private static final Set<String> CONTRIBUTION_SORT_FIELDS = Set.of(
            "contributionDate", "createdAt", "amount", "type"
    );
    private static final RowMapper<IdempotencyRecord> IDEMPOTENCY_ROW_MAPPER = (resultSet, rowNumber) ->
            new IdempotencyRecord(
                    resultSet.getString("request_hash"),
                    resultSet.getObject("contribution_id", UUID.class)
            );

    private final GoalRepository goalRepository;
    private final GoalContributionRepository contributionRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;

    public GoalService(
            GoalRepository goalRepository,
            GoalContributionRepository contributionRepository,
            UserRepository userRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.goalRepository = goalRepository;
        this.contributionRepository = contributionRepository;
        this.userRepository = userRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<GoalResponse> list(UUID userId, boolean includeArchived, Pageable pageable) {
        validatePageable(pageable, GOAL_SORT_FIELDS);
        var goals = includeArchived
                ? goalRepository.findAllByUser_Id(userId, pageable)
                : goalRepository.findAllByUser_IdAndArchivedAtIsNull(userId, pageable);
        Map<UUID, BigDecimal> savedAmounts = new HashMap<>();
        contributionRepository.totalsByUser(userId, GoalContributionType.CONTRIBUTION)
                .forEach(total -> savedAmounts.put(total.getGoalId(), total.getSavedAmount()));
        return new PageResponse<>(
                goals.getContent().stream()
                        .map(goal -> toGoalResponse(goal, savedAmounts.getOrDefault(goal.getId(), BigDecimal.ZERO)))
                        .toList(),
                goals.getNumber(),
                goals.getSize(),
                goals.getTotalElements(),
                goals.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public GoalResponse get(UUID userId, UUID goalId) {
        Goal goal = findOwnedGoal(userId, goalId);
        return toGoalResponse(goal, savedAmount(userId, goalId));
    }

    @Transactional
    public GoalResponse create(UUID userId, CreateGoalRequest request) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Goal goal = goalRepository.saveAndFlush(new Goal(
                user,
                request.name().trim(),
                request.targetAmount(),
                request.targetDate()
        ));
        return toGoalResponse(goal, BigDecimal.ZERO);
    }

    @Transactional
    public GoalResponse update(UUID userId, UUID goalId, UpdateGoalRequest request) {
        Goal goal = findActiveGoalForUpdate(userId, goalId);
        goal.update(request.name().trim(), request.targetAmount(), request.targetDate());
        goalRepository.saveAndFlush(goal);
        return toGoalResponse(goal, savedAmount(userId, goalId));
    }

    @Transactional
    public void archive(UUID userId, UUID goalId) {
        findActiveGoalForUpdate(userId, goalId).archive(Instant.now());
    }

    @Transactional(readOnly = true)
    public PageResponse<GoalContributionResponse> contributions(UUID userId, UUID goalId, Pageable pageable) {
        findOwnedGoal(userId, goalId);
        validatePageable(pageable, CONTRIBUTION_SORT_FIELDS);
        var contributions = contributionRepository.findAllByGoal_IdAndUser_Id(goalId, userId, pageable);
        return new PageResponse<>(
                contributions.getContent().stream().map(GoalService::toContributionResponse).toList(),
                contributions.getNumber(),
                contributions.getSize(),
                contributions.getTotalElements(),
                contributions.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public GoalContributionResponse contribution(UUID userId, UUID goalId, UUID contributionId) {
        findOwnedGoal(userId, goalId);
        GoalContribution contribution = contributionRepository
                .findByIdAndGoal_IdAndUser_Id(contributionId, goalId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal contribution not found."));
        return toContributionResponse(contribution);
    }

    @Transactional
    public GoalContributionResult addContribution(
            UUID userId,
            UUID goalId,
            String idempotencyKey,
            GoalContributionRequest request
    ) {
        validateIdempotencyKey(idempotencyKey);
        validateContributionDate(request.contributionDate());
        String normalizedKey = idempotencyKey.trim();
        String requestHash = hashRequest(goalId, request);
        int inserted = jdbcTemplate.update("""
                INSERT INTO goal_contribution_idempotency (user_id, idempotency_key, request_hash, created_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (user_id, idempotency_key) DO NOTHING
                """, userId, normalizedKey, requestHash, OffsetDateTime.now(ZoneOffset.UTC));
        IdempotencyRecord existing = jdbcTemplate.queryForObject("""
                SELECT request_hash, contribution_id
                FROM goal_contribution_idempotency
                WHERE user_id = ? AND idempotency_key = ?
                FOR UPDATE
                """, IDEMPOTENCY_ROW_MAPPER, userId, normalizedKey);
        if (existing == null) {
            throw new IllegalStateException("Goal contribution idempotency record was not available.");
        }
        if (!existing.requestHash().equals(requestHash)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This idempotency key was already used with a different contribution."
            );
        }
        if (existing.contributionId() != null) {
            GoalContribution previousContribution = contributionRepository
                    .findByIdAndGoal_IdAndUser_Id(existing.contributionId(), goalId, userId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Goal contribution idempotency record references a missing contribution."
                    ));
            return new GoalContributionResult(toContributionResponse(previousContribution), false);
        }
        if (inserted == 0) {
            throw new IllegalStateException("An incomplete goal contribution idempotency record was found.");
        }

        Goal goal = findActiveGoalForUpdate(userId, goalId);
        if (request.type() == GoalContributionType.WITHDRAWAL) {
            BigDecimal savedAtEventDate = contributionRepository.savedAmountThroughDate(
                    goalId,
                    userId,
                    request.contributionDate(),
                    GoalContributionType.CONTRIBUTION
            );
            if (savedAtEventDate.compareTo(request.amount()) < 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Withdrawal cannot exceed the goal balance on its event date."
                );
            }
        }

        GoalContribution contribution = contributionRepository.saveAndFlush(new GoalContribution(
                goal,
                goal.getUser(),
                request.type(),
                request.amount(),
                request.contributionDate(),
                normalizeDescription(request.description())
        ));
        int linked = jdbcTemplate.update("""
                UPDATE goal_contribution_idempotency
                SET contribution_id = ?
                WHERE user_id = ? AND idempotency_key = ? AND contribution_id IS NULL
                """, contribution.getId(), userId, normalizedKey);
        if (linked != 1) {
            throw new IllegalStateException("Unable to link idempotency key to its goal contribution.");
        }
        return new GoalContributionResult(toContributionResponse(contribution), true);
    }

    private Goal findOwnedGoal(UUID userId, UUID goalId) {
        return goalRepository.findByIdAndUser_Id(goalId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal not found."));
    }

    private Goal findActiveGoalForUpdate(UUID userId, UUID goalId) {
        return goalRepository.findActiveByIdAndUserIdForUpdate(goalId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Goal not found."));
    }

    private BigDecimal savedAmount(UUID userId, UUID goalId) {
        return contributionRepository.savedAmount(goalId, userId, GoalContributionType.CONTRIBUTION);
    }

    private static GoalResponse toGoalResponse(Goal goal, BigDecimal savedAmount) {
        BigDecimal remainingAmount = goal.getTargetAmount().subtract(savedAmount).max(BigDecimal.ZERO);
        GoalStatus status = goal.getArchivedAt() != null
                ? GoalStatus.ARCHIVED
                : savedAmount.compareTo(goal.getTargetAmount()) >= 0 ? GoalStatus.COMPLETED : GoalStatus.ACTIVE;
        return new GoalResponse(
                goal.getId(),
                goal.getName(),
                goal.getTargetAmount(),
                goal.getTargetDate(),
                savedAmount,
                remainingAmount,
                savedAmount.multiply(PERCENTAGE_MULTIPLIER)
                        .divide(goal.getTargetAmount(), 2, RoundingMode.HALF_UP),
                status,
                goal.getCurrency(),
                goal.getCreatedAt(),
                goal.getUpdatedAt(),
                goal.getArchivedAt()
        );
    }

    private static GoalContributionResponse toContributionResponse(GoalContribution contribution) {
        return new GoalContributionResponse(
                contribution.getId(),
                contribution.getType(),
                contribution.getAmount(),
                contribution.getContributionDate(),
                contribution.getDescription(),
                contribution.getCreatedAt()
        );
    }

    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }

    private static void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must contain between 1 and 100 characters."
            );
        }
    }

    private static void validateContributionDate(LocalDate contributionDate) {
        if (contributionDate.isAfter(LocalDate.now(FINANCIAL_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Goal contribution date cannot be in the future.");
        }
    }

    private static String hashRequest(UUID goalId, GoalContributionRequest request) {
        String description = normalizeDescription(request.description());
        String canonical = String.join("\n",
                goalId.toString(),
                request.type().name(),
                request.amount().stripTrailingZeros().toPlainString(),
                request.contributionDate().toString(),
                description == null ? "" : description
        );
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    private static void validatePageable(Pageable pageable, Set<String> sortableFields) {
        if (pageable.getPageSize() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must not exceed 100.");
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!sortableFields.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field.");
            }
        }
    }

    public record GoalContributionResult(GoalContributionResponse contribution, boolean created) {
    }

    record IdempotencyRecord(String requestHash, UUID contributionId) {
    }
}
