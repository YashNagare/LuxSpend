package com.luxspend.backend.budget;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.budget.dto.BudgetResponse;
import com.luxspend.backend.budget.dto.CreateBudgetRequest;
import com.luxspend.backend.budget.dto.UpdateBudgetRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public BudgetResponse getForMonth(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam LocalDate monthStart
    ) {
        return budgetService.getForMonth(userId(jwt), monthStart);
    }

    @GetMapping("/{budgetId}")
    public BudgetResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID budgetId) {
        return budgetService.get(userId(jwt), budgetId);
    }

    @PostMapping
    public ResponseEntity<BudgetResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateBudgetRequest request
    ) {
        BudgetResponse budget = budgetService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/budgets/" + budget.id())).body(budget);
    }

    @PutMapping("/{budgetId}")
    public BudgetResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID budgetId,
            @Valid @RequestBody UpdateBudgetRequest request
    ) {
        return budgetService.update(userId(jwt), budgetId, request);
    }

    @DeleteMapping("/{budgetId}")
    public ResponseEntity<Void> archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID budgetId) {
        budgetService.archive(userId(jwt), budgetId);
        return ResponseEntity.noContent().build();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
