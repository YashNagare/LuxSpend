package com.luxspend.backend.budget;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetCategoryLimitRepository extends JpaRepository<BudgetCategoryLimit, UUID> {

    List<BudgetCategoryLimit> findAllByBudget_IdAndUser_IdOrderByCategory_NameAsc(UUID budgetId, UUID userId);

    void deleteAllByBudget_IdAndUser_Id(UUID budgetId, UUID userId);
}
