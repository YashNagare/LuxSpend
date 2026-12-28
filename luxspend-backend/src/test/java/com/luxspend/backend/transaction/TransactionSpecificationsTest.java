package com.luxspend.backend.transaction;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyChar;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TransactionSpecificationsTest {

    @Test
    void buildsUserScopedActiveTransactionPredicatesWithEveryOptionalFilter() {
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class, org.mockito.Answers.RETURNS_DEEP_STUBS);
        Root<FinancialTransaction> root = mock(Root.class, org.mockito.Answers.RETURNS_DEEP_STUBS);
        UUID userId = UUID.randomUUID();
        TransactionFilter filter = new TransactionFilter(
                TransactionType.EXPENSE,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31),
                UUID.randomUUID(),
                UUID.randomUUID(),
                PaymentMode.UPI,
                "  food%_\\shop  ",
                new BigDecimal("5.00"),
                new BigDecimal("50.00")
        );

        Predicate result = TransactionSpecifications.forUser(userId, filter)
                .toPredicate(root, null, criteriaBuilder);

        assertNotNull(result);
        ArgumentCaptor<String> patterns = ArgumentCaptor.forClass(String.class);
        verify(criteriaBuilder, times(2)).like(any(), patterns.capture(), anyChar());
        verify(criteriaBuilder).greaterThanOrEqualTo(
                any(jakarta.persistence.criteria.Expression.class),
                any(LocalDate.class)
        );
        verify(criteriaBuilder).greaterThanOrEqualTo(
                any(jakarta.persistence.criteria.Expression.class),
                any(BigDecimal.class)
        );
        verify(criteriaBuilder).lessThanOrEqualTo(
                any(jakarta.persistence.criteria.Expression.class),
                any(LocalDate.class)
        );
        verify(criteriaBuilder).lessThanOrEqualTo(
                any(jakarta.persistence.criteria.Expression.class),
                any(BigDecimal.class)
        );
        assertEquals(List.of("%food\\%\\_\\\\shop%", "%food\\%\\_\\\\shop%"), patterns.getAllValues());
    }

    @Test
    void includesOnlyOwnerAndActivePredicatesWhenNoOptionalFiltersArePresent() {
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class, org.mockito.Answers.RETURNS_DEEP_STUBS);
        Root<FinancialTransaction> root = mock(Root.class, org.mockito.Answers.RETURNS_DEEP_STUBS);
        TransactionSpecifications.forUser(UUID.randomUUID(), new TransactionFilter(
                null, null, null, null, null, null, null, null, null
        )).toPredicate(root, null, criteriaBuilder);

        verify(criteriaBuilder).and(any(Predicate[].class));
        verify(criteriaBuilder).isNull(any());
        verify(criteriaBuilder).equal(any(jakarta.persistence.criteria.Expression.class), any(UUID.class));
    }
}
