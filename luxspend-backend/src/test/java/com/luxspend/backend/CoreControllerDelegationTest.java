package com.luxspend.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.budget.BudgetController;
import com.luxspend.backend.budget.BudgetService;
import com.luxspend.backend.budget.dto.BudgetResponse;
import com.luxspend.backend.budget.dto.CreateBudgetRequest;
import com.luxspend.backend.budget.dto.UpdateBudgetRequest;
import com.luxspend.backend.card.CardController;
import com.luxspend.backend.card.CardService;
import com.luxspend.backend.card.dto.CardRequest;
import com.luxspend.backend.card.dto.CardResponse;
import com.luxspend.backend.category.CategoryController;
import com.luxspend.backend.category.CategoryService;
import com.luxspend.backend.category.dto.CategoryResponse;
import com.luxspend.backend.category.dto.CreateCategoryRequest;
import com.luxspend.backend.category.dto.UpdateCategoryRequest;
import com.luxspend.backend.goal.GoalController;
import com.luxspend.backend.goal.GoalService;
import com.luxspend.backend.goal.GoalStatus;
import com.luxspend.backend.goal.dto.CreateGoalRequest;
import com.luxspend.backend.goal.dto.GoalContributionRequest;
import com.luxspend.backend.goal.dto.GoalContributionResponse;
import com.luxspend.backend.goal.dto.GoalResponse;
import com.luxspend.backend.goal.dto.UpdateGoalRequest;
import com.luxspend.backend.investment.InvestmentController;
import com.luxspend.backend.investment.InvestmentService;
import com.luxspend.backend.investment.dto.CreateInvestmentRequest;
import com.luxspend.backend.investment.dto.CreateInvestmentValuationRequest;
import com.luxspend.backend.investment.dto.InvestmentResponse;
import com.luxspend.backend.investment.dto.InvestmentSummaryResponse;
import com.luxspend.backend.investment.dto.InvestmentValuationResponse;
import com.luxspend.backend.investment.dto.UpdateInvestmentRequest;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class CoreControllerDelegationTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Jwt JWT = Jwt.withTokenValue("access-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build();

    @Test
    void categoryControllerDelegatesCrudAndScopesToOwner() {
        CategoryService service = mock(CategoryService.class);
        CategoryController controller = new CategoryController(service);
        UUID id = UUID.randomUUID();
        CategoryResponse response = mock(CategoryResponse.class);
        when(response.id()).thenReturn(id);
        when(service.get(USER_ID, id)).thenReturn(response);
        when(service.create(eq(USER_ID), any())).thenReturn(response);
        when(service.update(eq(USER_ID), eq(id), any())).thenReturn(response);

        controller.list(JWT, true);
        assertEquals(response, controller.get(JWT, id));
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(response, controller.update(JWT, id, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, id).getStatusCode());
        verify(service).archive(USER_ID, id);
    }

    @Test
    void budgetControllerDelegatesMonthlyAndCrudOperations() {
        BudgetService service = mock(BudgetService.class);
        BudgetController controller = new BudgetController(service);
        UUID id = UUID.randomUUID();
        LocalDate month = LocalDate.of(2026, 7, 1);
        BudgetResponse response = mock(BudgetResponse.class);
        when(response.id()).thenReturn(id);
        when(service.getForMonth(USER_ID, month)).thenReturn(response);
        when(service.get(USER_ID, id)).thenReturn(response);
        when(service.create(eq(USER_ID), any())).thenReturn(response);
        when(service.update(eq(USER_ID), eq(id), any())).thenReturn(response);

        assertEquals(response, controller.getForMonth(JWT, month));
        assertEquals(response, controller.get(JWT, id));
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(response, controller.update(JWT, id, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, id).getStatusCode());
        verify(service).archive(USER_ID, id);
    }

    @Test
    void cardControllerCoversPagingSortAndCrudDelegation() {
        CardService service = mock(CardService.class);
        CardController controller = new CardController(service);
        UUID id = UUID.randomUUID();
        CardResponse response = mock(CardResponse.class);
        when(response.id()).thenReturn(id);
        when(service.list(eq(USER_ID), eq(true), any(Pageable.class))).thenReturn(mock(PageResponse.class));
        when(service.get(USER_ID, id)).thenReturn(response);
        when(service.create(eq(USER_ID), any())).thenReturn(response);
        when(service.update(eq(USER_ID), eq(id), any())).thenReturn(response);

        controller.list(JWT, true, 1, 10, "nickname,desc");
        assertEquals(response, controller.get(JWT, id));
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(response, controller.update(JWT, id, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, id).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, false, 0, 101, "nickname")
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, false, 0, 10, "nickname,invalid")
        ).getStatusCode());
        verify(service).archive(USER_ID, id);
    }

    @Test
    void goalControllerCoversContributionIdempotencyAndPagingBranches() {
        GoalService service = mock(GoalService.class);
        GoalController controller = new GoalController(service);
        UUID id = UUID.randomUUID();
        UUID contributionId = UUID.randomUUID();
        GoalResponse goal = mock(GoalResponse.class);
        GoalContributionResponse contribution = mock(GoalContributionResponse.class);
        when(goal.id()).thenReturn(id);
        when(contribution.id()).thenReturn(contributionId);
        when(service.list(eq(USER_ID), eq(true), any(Pageable.class))).thenReturn(mock(PageResponse.class));
        when(service.get(USER_ID, id)).thenReturn(goal);
        when(service.create(eq(USER_ID), any())).thenReturn(goal);
        when(service.update(eq(USER_ID), eq(id), any())).thenReturn(goal);
        when(service.contributions(eq(USER_ID), eq(id), any(Pageable.class))).thenReturn(mock(PageResponse.class));
        when(service.contribution(USER_ID, id, contributionId)).thenReturn(contribution);
        when(service.addContribution(eq(USER_ID), eq(id), eq("key"), any()))
                .thenReturn(new GoalService.GoalContributionResult(contribution, true),
                        new GoalService.GoalContributionResult(contribution, false));

        controller.list(JWT, true, 0, 10, "name,desc");
        assertEquals(goal, controller.get(JWT, id));
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(goal, controller.update(JWT, id, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, id).getStatusCode());
        controller.contributions(JWT, id, 0, 10, "contributionDate,asc");
        assertEquals(contribution, controller.contribution(JWT, id, contributionId));
        assertEquals(HttpStatus.CREATED, controller.addContribution(JWT, id, "key", null).getStatusCode());
        assertEquals(HttpStatus.OK, controller.addContribution(JWT, id, "key", null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, false, -1, 10, "name")
        ).getStatusCode());
    }

    @Test
    void investmentControllerCoversValuationCreateAndRetryResponses() {
        InvestmentService service = mock(InvestmentService.class);
        InvestmentController controller = new InvestmentController(service);
        UUID id = UUID.randomUUID();
        InvestmentResponse investment = mock(InvestmentResponse.class);
        InvestmentValuationResponse valuation = mock(InvestmentValuationResponse.class);
        when(investment.id()).thenReturn(id);
        when(service.list(eq(USER_ID), eq(true), any(Pageable.class))).thenReturn(mock(PageResponse.class));
        when(service.summary(USER_ID)).thenReturn(mock(InvestmentSummaryResponse.class));
        when(service.get(USER_ID, id)).thenReturn(investment);
        when(service.create(eq(USER_ID), any())).thenReturn(investment);
        when(service.update(eq(USER_ID), eq(id), any())).thenReturn(investment);
        when(service.valuations(eq(USER_ID), eq(id), any(Pageable.class))).thenReturn(mock(PageResponse.class));
        when(service.addValuation(eq(USER_ID), eq(id), any()))
                .thenReturn(new InvestmentService.ValuationResult(valuation, true),
                        new InvestmentService.ValuationResult(valuation, false));

        controller.list(JWT, true, 0, 10, "name,desc");
        assertEquals(investment, controller.get(JWT, id));
        controller.summary(JWT);
        assertEquals(HttpStatus.CREATED, controller.create(JWT, null).getStatusCode());
        assertEquals(investment, controller.update(JWT, id, null));
        assertEquals(HttpStatus.NO_CONTENT, controller.archive(JWT, id).getStatusCode());
        controller.valuations(JWT, id, 0, 10, "valuationDate,asc");
        assertEquals(HttpStatus.CREATED, controller.addValuation(JWT, id, null).getStatusCode());
        assertEquals(HttpStatus.OK, controller.addValuation(JWT, id, null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(
                ResponseStatusException.class,
                () -> controller.list(JWT, false, 0, 10, "name,invalid")
        ).getStatusCode());
        verify(service).archive(USER_ID, id);
    }
}
