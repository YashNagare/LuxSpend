package com.luxspend.backend.goal;

import java.net.URI;
import java.util.UUID;

import com.luxspend.backend.goal.dto.CreateGoalRequest;
import com.luxspend.backend.goal.dto.GoalContributionRequest;
import com.luxspend.backend.goal.dto.GoalContributionResponse;
import com.luxspend.backend.goal.dto.GoalResponse;
import com.luxspend.backend.goal.dto.UpdateGoalRequest;
import com.luxspend.backend.transaction.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/goals")
public class GoalController {

    private final GoalService goalService;

    public GoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @GetMapping
    public PageResponse<GoalResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean includeArchived,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name,asc") String sort
    ) {
        return goalService.list(userId(jwt), includeArchived, pageable(page, size, sort));
    }

    @GetMapping("/{goalId}")
    public GoalResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID goalId) {
        return goalService.get(userId(jwt), goalId);
    }

    @PostMapping
    public ResponseEntity<GoalResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateGoalRequest request
    ) {
        GoalResponse goal = goalService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/goals/" + goal.id())).body(goal);
    }

    @PutMapping("/{goalId}")
    public GoalResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID goalId,
            @Valid @RequestBody UpdateGoalRequest request
    ) {
        return goalService.update(userId(jwt), goalId, request);
    }

    @DeleteMapping("/{goalId}")
    public ResponseEntity<Void> archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID goalId) {
        goalService.archive(userId(jwt), goalId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{goalId}/contributions")
    public PageResponse<GoalContributionResponse> contributions(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID goalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "contributionDate,desc") String sort
    ) {
        return goalService.contributions(userId(jwt), goalId, pageable(page, size, sort));
    }

    @GetMapping("/{goalId}/contributions/{contributionId}")
    public GoalContributionResponse contribution(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID goalId,
            @PathVariable UUID contributionId
    ) {
        return goalService.contribution(userId(jwt), goalId, contributionId);
    }

    @PostMapping("/{goalId}/contributions")
    public ResponseEntity<GoalContributionResponse> addContribution(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID goalId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody GoalContributionRequest request
    ) {
        GoalService.GoalContributionResult result = goalService.addContribution(
                userId(jwt), goalId, idempotencyKey, request
        );
        URI location = URI.create(
                "/api/v1/goals/" + goalId + "/contributions/" + result.contribution().id()
        );
        return result.created()
                ? ResponseEntity.created(location).body(result.contribution())
                : ResponseEntity.ok(result.contribution());
    }

    private static Pageable pageable(int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be nonnegative and size must be 1-100."
            );
        }
        return PageRequest.of(page, size, parseSort(sort));
    }

    private static Sort parseSort(String sort) {
        String[] parts = sort.split(",", -1);
        if (parts.length > 2 || parts[0].isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort must be a field and optional direction.");
        }
        Sort.Direction direction;
        if (parts.length == 1 || parts[1].equalsIgnoreCase("asc")) {
            direction = Sort.Direction.ASC;
        } else if (parts[1].equalsIgnoreCase("desc")) {
            direction = Sort.Direction.DESC;
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort direction must be asc or desc.");
        }
        return Sort.by(direction, parts[0]);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
