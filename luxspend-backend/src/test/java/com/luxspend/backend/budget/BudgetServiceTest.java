package com.luxspend.backend.budget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.budget.dto.BudgetCategoryLimitRequest;
import com.luxspend.backend.budget.dto.CreateBudgetRequest;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryRepository;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.transaction.ExpenseCategoryTotal;
import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class BudgetServiceTest {

    @Test
    void parentCategorySpendingIncludesSubcategoriesAndOverspendingRemainsVisible() {
        BudgetRepository budgetRepository = mock(BudgetRepository.class);
        BudgetCategoryLimitRepository categoryLimitRepository = mock(BudgetCategoryLimitRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BudgetService service = new BudgetService(
                budgetRepository,
                categoryLimitRepository,
                categoryRepository,
                transactionRepository,
                userRepository
        );
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate monthStart = LocalDate.of(2025, 1, 1);
        Budget budget = new Budget(owner, monthStart, new BigDecimal("1000.00"));
        Category parent = new Category(owner, "Food", CategoryType.EXPENSE, null);
        Category child = new Category(owner, "Groceries", CategoryType.EXPENSE, parent);
        Category other = new Category(owner, "Travel", CategoryType.EXPENSE, null);
        BudgetCategoryLimit limit = new BudgetCategoryLimit(budget, owner, parent, new BigDecimal("500.00"));
        ExpenseCategoryTotal parentSpend = total(parent.getId(), "Food", "50.00");
        ExpenseCategoryTotal childSpend = total(child.getId(), "Groceries", "300.00");
        ExpenseCategoryTotal otherSpend = total(other.getId(), "Travel", "850.00");
        when(budgetRepository.findByUser_IdAndMonthStartAndArchivedAtIsNull(userId, monthStart))
                .thenReturn(Optional.of(budget));
        when(transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId,
                com.luxspend.backend.transaction.TransactionType.EXPENSE,
                monthStart,
                LocalDate.of(2025, 1, 31)
        )).thenReturn(new BigDecimal("1200.00"));
        when(transactionRepository.findAllCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                userId,
                com.luxspend.backend.transaction.TransactionType.EXPENSE,
                monthStart,
                LocalDate.of(2025, 1, 31)
        )).thenReturn(List.of(parentSpend, childSpend, otherSpend));
        when(categoryRepository.findAllByUser_IdOrderByTypeAscNameAsc(userId))
                .thenReturn(List.of(parent, child, other));
        when(categoryLimitRepository.findAllByBudget_IdAndUser_IdOrderByCategory_NameAsc(
                budget.getId(),
                userId
        )).thenReturn(List.of(limit));

        var response = service.getForMonth(userId, monthStart);

        assertEquals(new BigDecimal("1200.00"), response.totalSpent());
        assertEquals(new BigDecimal("-200.00"), response.remaining());
        assertEquals(new BigDecimal("120.00"), response.spentPercent());
        assertEquals(new BigDecimal("350.00"), response.categoryLimits().getFirst().spent());
        assertEquals(new BigDecimal("70.00"), response.categoryLimits().getFirst().spentPercent());
    }

    @Test
    void overlappingParentAndChildLimitsAreRejected() {
        BudgetRepository budgetRepository = mock(BudgetRepository.class);
        BudgetCategoryLimitRepository categoryLimitRepository = mock(BudgetCategoryLimitRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BudgetService service = new BudgetService(
                budgetRepository,
                categoryLimitRepository,
                categoryRepository,
                transactionRepository,
                userRepository
        );
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Category parent = new Category(owner, "Home", CategoryType.EXPENSE, null);
        Category child = new Category(owner, "Utilities", CategoryType.EXPENSE, parent);
        LocalDate monthStart = LocalDate.of(2025, 2, 1);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(owner));
        when(budgetRepository.findByUser_IdAndMonthStartAndArchivedAtIsNull(userId, monthStart))
                .thenReturn(Optional.empty());
        when(categoryRepository.findAllByUser_IdOrderByTypeAscNameAsc(userId)).thenReturn(List.of(parent, child));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        userId,
                        new CreateBudgetRequest(
                                monthStart,
                                new BigDecimal("500.00"),
                                List.of(
                                        new BudgetCategoryLimitRequest(parent.getId(), new BigDecimal("200.00")),
                                        new BudgetCategoryLimitRequest(child.getId(), new BigDecimal("100.00"))
                                )
                        )
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(budgetRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any(Budget.class));
    }

    @Test
    void categoryAllocationsCannotExceedOverallBudget() {
        BudgetRepository budgetRepository = mock(BudgetRepository.class);
        BudgetCategoryLimitRepository categoryLimitRepository = mock(BudgetCategoryLimitRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BudgetService service = new BudgetService(
                budgetRepository,
                categoryLimitRepository,
                categoryRepository,
                transactionRepository,
                userRepository
        );
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Category food = new Category(owner, "Food", CategoryType.EXPENSE, null);
        LocalDate monthStart = LocalDate.of(2025, 3, 1);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(owner));
        when(budgetRepository.findByUser_IdAndMonthStartAndArchivedAtIsNull(userId, monthStart))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        userId,
                        new CreateBudgetRequest(
                                monthStart,
                                new BigDecimal("500.00"),
                                List.of(new BudgetCategoryLimitRequest(food.getId(), new BigDecimal("600.00")))
                        )
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(categoryRepository, never()).findAllByUser_IdOrderByTypeAscNameAsc(userId);
        verify(budgetRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any(Budget.class));
    }

    private static ExpenseCategoryTotal total(UUID categoryId, String name, String amount) {
        ExpenseCategoryTotal total = mock(ExpenseCategoryTotal.class);
        when(total.getCategoryId()).thenReturn(categoryId);
        when(total.getCategoryName()).thenReturn(name);
        when(total.getAmount()).thenReturn(new BigDecimal(amount));
        return total;
    }
}
