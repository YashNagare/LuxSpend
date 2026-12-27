package com.luxspend.backend.budget;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.budget.dto.BudgetCategoryLimitRequest;
import com.luxspend.backend.budget.dto.BudgetCategoryLimitResponse;
import com.luxspend.backend.budget.dto.BudgetResponse;
import com.luxspend.backend.budget.dto.CreateBudgetRequest;
import com.luxspend.backend.budget.dto.UpdateBudgetRequest;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryRepository;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.transaction.ExpenseCategoryTotal;
import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BudgetService {

    private static final BigDecimal PERCENTAGE_MULTIPLIER = new BigDecimal("100");

    private final BudgetRepository budgetRepository;
    private final BudgetCategoryLimitRepository categoryLimitRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public BudgetService(
            BudgetRepository budgetRepository,
            BudgetCategoryLimitRepository categoryLimitRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository
    ) {
        this.budgetRepository = budgetRepository;
        this.categoryLimitRepository = categoryLimitRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public BudgetResponse getForMonth(UUID userId, LocalDate monthStart) {
        validateMonthStart(monthStart);
        Budget budget = budgetRepository.findByUser_IdAndMonthStartAndArchivedAtIsNull(userId, monthStart)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget not found for month."));
        return toResponse(userId, budget);
    }

    @Transactional(readOnly = true)
    public BudgetResponse get(UUID userId, UUID budgetId) {
        Budget budget = budgetRepository.findByIdAndUser_Id(budgetId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget not found."));
        return toResponse(userId, budget);
    }

    @Transactional
    public BudgetResponse create(UUID userId, CreateBudgetRequest request) {
        validateMonthStart(request.monthStart());
        AppUser user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (budgetRepository.findByUser_IdAndMonthStartAndArchivedAtIsNull(userId, request.monthStart()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An active budget already exists for this month.");
        }
        List<ValidatedLimit> categoryLimits = validateCategoryLimits(
                userId,
                request.totalLimit(),
                request.categoryLimits()
        );
        Budget budget = budgetRepository.saveAndFlush(new Budget(user, request.monthStart(), request.totalLimit()));
        saveCategoryLimits(budget, user, categoryLimits);
        return toResponse(userId, budget);
    }

    @Transactional
    public BudgetResponse update(UUID userId, UUID budgetId, UpdateBudgetRequest request) {
        Budget budget = findActiveForUpdate(userId, budgetId);
        List<ValidatedLimit> categoryLimits = validateCategoryLimits(
                userId,
                request.totalLimit(),
                request.categoryLimits()
        );
        budget.updateTotalLimit(request.totalLimit());
        budgetRepository.saveAndFlush(budget);
        categoryLimitRepository.deleteAllByBudget_IdAndUser_Id(budgetId, userId);
        saveCategoryLimits(budget, budget.getUser(), categoryLimits);
        return toResponse(userId, budget);
    }

    @Transactional
    public void archive(UUID userId, UUID budgetId) {
        findActiveForUpdate(userId, budgetId).archive(Instant.now());
    }

    private Budget findActiveForUpdate(UUID userId, UUID budgetId) {
        return budgetRepository.findActiveByIdAndUserIdForUpdate(budgetId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget not found."));
    }

    private List<ValidatedLimit> validateCategoryLimits(
            UUID userId,
            BigDecimal totalLimit,
            List<BudgetCategoryLimitRequest> requests
    ) {
        Set<UUID> requestedCategoryIds = new HashSet<>();
        BigDecimal categoryTotal = BigDecimal.ZERO;
        for (BudgetCategoryLimitRequest request : requests) {
            if (!requestedCategoryIds.add(request.categoryId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A category can have only one budget limit.");
            }
            categoryTotal = categoryTotal.add(request.amount());
        }
        if (categoryTotal.compareTo(totalLimit) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Category limits cannot exceed the overall monthly budget."
            );
        }

        List<Category> categories = categoryRepository.findAllByUser_IdOrderByTypeAscNameAsc(userId);
        Map<UUID, Category> categoriesById = new HashMap<>();
        Map<UUID, UUID> parentByCategory = new HashMap<>();
        for (Category category : categories) {
            categoriesById.put(category.getId(), category);
            if (category.getParent() != null) {
                parentByCategory.put(category.getId(), category.getParent().getId());
            }
        }

        List<ValidatedLimit> validatedLimits = new ArrayList<>();
        for (BudgetCategoryLimitRequest request : requests) {
            Category category = categoriesById.get(request.categoryId());
            if (category == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found.");
            }
            if (category.isArchived()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived categories cannot have budget limits.");
            }
            if (category.getType() != CategoryType.EXPENSE) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Budget limits require expense categories.");
            }
            UUID parentId = parentByCategory.get(category.getId());
            while (parentId != null) {
                if (requestedCategoryIds.contains(parentId)) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "A budget cannot limit both a category and its subcategory."
                    );
                }
                parentId = parentByCategory.get(parentId);
            }
            validatedLimits.add(new ValidatedLimit(category, request.amount()));
        }
        return validatedLimits;
    }

    private void saveCategoryLimits(Budget budget, AppUser user, List<ValidatedLimit> categoryLimits) {
        if (categoryLimits.isEmpty()) {
            return;
        }
        categoryLimitRepository.saveAll(categoryLimits.stream()
                .map(limit -> new BudgetCategoryLimit(budget, user, limit.category(), limit.amount()))
                .toList());
    }

    private BudgetResponse toResponse(UUID userId, Budget budget) {
        LocalDate monthStart = budget.getMonthStart();
        LocalDate monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth());
        BigDecimal totalSpent = transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId,
                TransactionType.EXPENSE,
                monthStart,
                monthEnd
        );
        Map<UUID, BigDecimal> categorySpending = categorySpending(userId, monthStart, monthEnd);
        List<BudgetCategoryLimitResponse> categoryLimits = categoryLimitRepository
                .findAllByBudget_IdAndUser_IdOrderByCategory_NameAsc(budget.getId(), userId)
                .stream()
                .map(limit -> toCategoryResponse(limit, categorySpending))
                .toList();
        return new BudgetResponse(
                budget.getId(),
                monthStart,
                monthEnd,
                budget.getTotalLimit(),
                totalSpent,
                budget.getTotalLimit().subtract(totalSpent),
                percentage(totalSpent, budget.getTotalLimit()),
                budget.getCurrency(),
                categoryLimits,
                budget.getCreatedAt(),
                budget.getUpdatedAt(),
                budget.getArchivedAt()
        );
    }

    private Map<UUID, BigDecimal> categorySpending(UUID userId, LocalDate from, LocalDate to) {
        Map<UUID, BigDecimal> totals = new HashMap<>();
        List<ExpenseCategoryTotal> directTotals = transactionRepository
                .findAllCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                        userId,
                        TransactionType.EXPENSE,
                        from,
                        to
                );
        directTotals.forEach(total -> totals.put(total.getCategoryId(), total.getAmount()));

        Map<UUID, UUID> parentByCategory = new HashMap<>();
        categoryRepository.findAllByUser_IdOrderByTypeAscNameAsc(userId).forEach(category -> {
            if (category.getParent() != null) {
                parentByCategory.put(category.getId(), category.getParent().getId());
            }
        });
        for (ExpenseCategoryTotal total : directTotals) {
            UUID parentId = parentByCategory.get(total.getCategoryId());
            while (parentId != null) {
                totals.merge(parentId, total.getAmount(), BigDecimal::add);
                parentId = parentByCategory.get(parentId);
            }
        }
        return totals;
    }

    private static BudgetCategoryLimitResponse toCategoryResponse(
            BudgetCategoryLimit limit,
            Map<UUID, BigDecimal> categorySpending
    ) {
        BigDecimal spent = categorySpending.getOrDefault(limit.getCategory().getId(), BigDecimal.ZERO);
        return new BudgetCategoryLimitResponse(
                limit.getCategory().getId(),
                limit.getCategory().getName(),
                limit.getAmount(),
                spent,
                limit.getAmount().subtract(spent),
                percentage(spent, limit.getAmount())
        );
    }

    private static BigDecimal percentage(BigDecimal amount, BigDecimal limit) {
        return amount.multiply(PERCENTAGE_MULTIPLIER).divide(limit, 2, RoundingMode.HALF_UP);
    }

    private static void validateMonthStart(LocalDate monthStart) {
        if (monthStart.getDayOfMonth() != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Budget month must start on the first day.");
        }
    }

    private record ValidatedLimit(Category category, BigDecimal amount) {
    }
}
