package com.luxspend.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.account.AccountController;
import com.luxspend.backend.account.AccountService;
import com.luxspend.backend.account.dto.AccountResponse;
import com.luxspend.backend.account.dto.CreateAccountRequest;
import com.luxspend.backend.account.dto.UpdateAccountRequest;
import com.luxspend.backend.analytics.AnalyticsController;
import com.luxspend.backend.analytics.AnalyticsService;
import com.luxspend.backend.analytics.dto.AnalyticsBreakdownResponse;
import com.luxspend.backend.analytics.dto.AnalyticsOverviewResponse;
import com.luxspend.backend.analytics.dto.CashFlowResponse;
import com.luxspend.backend.dashboard.DashboardController;
import com.luxspend.backend.dashboard.DashboardService;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse;
import com.luxspend.backend.insight.InsightController;
import com.luxspend.backend.insight.InsightService;
import com.luxspend.backend.insight.dto.InsightResponse;
import com.luxspend.backend.search.SearchController;
import com.luxspend.backend.search.SearchService;
import com.luxspend.backend.search.dto.SearchResult;
import com.luxspend.backend.settings.UserSettingsController;
import com.luxspend.backend.settings.UserSettingsService;
import com.luxspend.backend.settings.dto.UserSettingsRequest;
import com.luxspend.backend.settings.dto.UserSettingsResponse;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class ControllerDelegationTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void accountControllerScopesReadsAndWritesToJwtSubject() {
        AccountService service = mock(AccountService.class);
        AccountController controller = new AccountController(service);
        UUID accountId = UUID.randomUUID();
        AccountResponse response = mock(AccountResponse.class);
        when(response.id()).thenReturn(accountId);
        when(service.get(USER_ID, accountId)).thenReturn(response);
        when(service.create(eq(USER_ID), any())).thenReturn(response);
        when(service.update(eq(USER_ID), eq(accountId), any())).thenReturn(response);

        controller.list(JWT, true);
        assertEquals(response, controller.get(JWT, accountId));
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(response, controller.update(JWT, accountId, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, accountId).getStatusCode());
        verify(service).list(USER_ID, true);
        verify(service).archive(USER_ID, accountId);
    }

    @Test
    void dashboardControllerUsesAuthenticatedUser() {
        DashboardService service = mock(DashboardService.class);
        DashboardSummaryResponse summary = mock(DashboardSummaryResponse.class);
        when(service.summary(USER_ID)).thenReturn(summary);

        assertEquals(summary, new DashboardController(service).summary(JWT));
    }

    @Test
    void insightControllerPassesDateRangeAndOwner() {
        InsightService service = mock(InsightService.class);
        List<InsightResponse> insights = List.of(mock(InsightResponse.class));
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        when(service.getInsights(USER_ID, from, to)).thenReturn(insights);

        assertEquals(insights, new InsightController(service).list(JWT, from, to));
    }

    @Test
    void searchControllerValidatesPaginationAndUsesJwtSubject() {
        SearchService service = mock(SearchService.class);
        SearchController controller = new SearchController(service);
        PageResponse<SearchResult> response = mock(PageResponse.class);
        when(service.search(eq(USER_ID), eq("food"), any(Pageable.class))).thenReturn(response);

        assertEquals(response, controller.search(JWT, "food", 1, 25));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.search(JWT, "food", -1, 20)
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.search(JWT, "food", 0, 101)
        ).getStatusCode());
    }

    @Test
    void analyticsControllerDelegatesRequestedReportAndRejectsInvalidPage() {
        AnalyticsService service = mock(AnalyticsService.class);
        AnalyticsController controller = new AnalyticsController(service);
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);
        AnalyticsOverviewResponse overview = mock(AnalyticsOverviewResponse.class);
        CashFlowResponse cashFlow = mock(CashFlowResponse.class);
        PageResponse<AnalyticsBreakdownResponse.CategoryItem> categories = mock(PageResponse.class);
        PageResponse<AnalyticsBreakdownResponse.AccountItem> accounts = mock(PageResponse.class);
        PageResponse<AnalyticsBreakdownResponse.PaymentModeItem> paymentModes = mock(PageResponse.class);
        PageResponse<AnalyticsBreakdownResponse.MerchantItem> merchants = mock(PageResponse.class);
        when(service.overview(USER_ID, from, to)).thenReturn(overview);
        when(service.cashFlow(USER_ID, from, to)).thenReturn(cashFlow);
        when(service.categories(eq(USER_ID), eq(from), eq(to), eq(TransactionType.INCOME), any(Pageable.class)))
                .thenReturn(categories);
        when(service.accounts(eq(USER_ID), eq(from), eq(to), any(Pageable.class))).thenReturn(accounts);
        when(service.paymentModes(eq(USER_ID), eq(from), eq(to), any(Pageable.class))).thenReturn(paymentModes);
        when(service.merchants(eq(USER_ID), eq(from), eq(to), any(Pageable.class))).thenReturn(merchants);

        assertEquals(overview, controller.overview(JWT, from, to));
        assertEquals(cashFlow, controller.cashFlow(JWT, from, to));
        assertEquals(categories, controller.categories(JWT, from, to, TransactionType.INCOME, 0, 20));
        assertEquals(accounts, controller.accounts(JWT, from, to, 0, 20));
        assertEquals(paymentModes, controller.paymentModes(JWT, from, to, 0, 20));
        assertEquals(merchants, controller.merchants(JWT, from, to, 0, 20));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.categories(JWT, from, to, TransactionType.EXPENSE, 0, 101)
        ).getStatusCode());
    }

    @Test
    void settingsControllerDelegatesGetAndUpdate() {
        UserSettingsService service = mock(UserSettingsService.class);
        UserSettingsResponse settings = mock(UserSettingsResponse.class);
        when(service.get(USER_ID)).thenReturn(settings);
        when(service.update(eq(USER_ID), any())).thenReturn(settings);
        UserSettingsController controller = new UserSettingsController(service);

        assertEquals(settings, controller.get(JWT));
        assertEquals(settings, controller.update(JWT, null));
    }
}
