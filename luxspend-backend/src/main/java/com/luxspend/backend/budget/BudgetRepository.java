package com.luxspend.backend.budget;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    Optional<Budget> findByUser_IdAndMonthStartAndArchivedAtIsNull(UUID userId, LocalDate monthStart);

    Optional<Budget> findByIdAndUser_Id(UUID budgetId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select budget
            from Budget budget
            where budget.id = :budgetId and budget.user.id = :userId and budget.archivedAt is null
            """)
    Optional<Budget> findActiveByIdAndUserIdForUpdate(
            @Param("budgetId") UUID budgetId,
            @Param("userId") UUID userId
    );
}
