package com.luxspend.backend.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<FinancialTransaction, UUID>,
        JpaSpecificationExecutor<FinancialTransaction> {

    Optional<FinancialTransaction> findByIdAndUser_IdAndArchivedAtIsNull(UUID transactionId, UUID userId);

    List<FinancialTransaction> findTop5ByUser_IdAndArchivedAtIsNullOrderByTransactionDateDescCreatedAtDesc(
            UUID userId
    );

    @Query("""
            select coalesce(sum(tx.amount), 0.00)
            from FinancialTransaction tx
            where tx.user.id = :userId
              and tx.type = :type
              and tx.archivedAt is null
              and tx.transactionDate between :from and :to
            """)
    BigDecimal sumByUserAndTypeAndTransactionDateBetween(
            @Param("userId") UUID userId,
            @Param("type") TransactionType type,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    @Query("""
            select tx.category.id as categoryId,
                   tx.category.name as categoryName,
                   sum(tx.amount) as amount
            from FinancialTransaction tx
            where tx.user.id = :userId
              and tx.type = :type
              and tx.archivedAt is null
              and tx.transactionDate between :from and :to
            group by tx.category.id, tx.category.name
            order by sum(tx.amount) desc, tx.category.name asc
            """)
    List<ExpenseCategoryTotal> findCategoryTotalsByUserAndTypeAndTransactionDateBetween(
            @Param("userId") UUID userId,
            @Param("type") TransactionType type,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable
    );

    @Query("""
            select tx.category.id as categoryId,
                   tx.category.name as categoryName,
                   sum(tx.amount) as amount
            from FinancialTransaction tx
            where tx.user.id = :userId
              and tx.type = :type
              and tx.archivedAt is null
              and tx.transactionDate between :from and :to
            group by tx.category.id, tx.category.name
            """)
    List<ExpenseCategoryTotal> findAllCategoryTotalsByUserAndTypeAndTransactionDateBetween(
            @Param("userId") UUID userId,
            @Param("type") TransactionType type,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    boolean existsByAccount_IdAndUser_Id(UUID accountId, UUID userId);

    boolean existsByCategory_IdAndUser_Id(UUID categoryId, UUID userId);
}
