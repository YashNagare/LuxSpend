package com.luxspend.backend.analytics;

import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.analytics.dto.AnalyticsBreakdownResponse;
import com.luxspend.backend.analytics.dto.AnalyticsOverviewResponse;
import com.luxspend.backend.analytics.dto.CashFlowResponse;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public AnalyticsOverviewResponse overview(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to
    ) {
        return analyticsService.overview(userId(jwt), from, to);
    }

    @GetMapping("/categories")
    public PageResponse<AnalyticsBreakdownResponse.CategoryItem> categories(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to,
            @RequestParam(defaultValue = "EXPENSE") TransactionType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return analyticsService.categories(userId(jwt), from, to, type, pageable(page, size));
    }

    @GetMapping("/cash-flow")
    public CashFlowResponse cashFlow(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to
    ) {
        return analyticsService.cashFlow(userId(jwt), from, to);
    }

    @GetMapping("/accounts")
    public PageResponse<AnalyticsBreakdownResponse.AccountItem> accounts(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return analyticsService.accounts(userId(jwt), from, to, pageable(page, size));
    }

    @GetMapping("/payment-modes")
    public PageResponse<AnalyticsBreakdownResponse.PaymentModeItem> paymentModes(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return analyticsService.paymentModes(userId(jwt), from, to, pageable(page, size));
    }

    @GetMapping("/merchants")
    public PageResponse<AnalyticsBreakdownResponse.MerchantItem> merchants(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return analyticsService.merchants(userId(jwt), from, to, pageable(page, size));
    }

    private static Pageable pageable(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be nonnegative and size must be 1-100.");
        }
        return PageRequest.of(page, size);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
