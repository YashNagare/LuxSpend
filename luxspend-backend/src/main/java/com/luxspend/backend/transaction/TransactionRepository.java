package com.luxspend.backend.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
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

    @Query(value = """
            SELECT CAST(date_trunc('month', transaction_date) AS date) AS "monthStart",
                   SUM(amount) AS amount
            FROM transactions
            WHERE user_id = :userId
              AND transaction_type = 'EXPENSE'
              AND archived_at IS NULL
              AND transaction_date >= :from
              AND transaction_date <= :to
            GROUP BY CAST(date_trunc('month', transaction_date) AS date)
            ORDER BY "monthStart"
            """, nativeQuery = true)
    List<MonthlyExpenseTotal> findMonthlyExpenseTotals(
            @Param("userId") UUID userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    @Query(value = """
            SELECT CAST(date_trunc('month', transaction_date) AS date) AS "monthStart",
                   transaction_type AS "type",
                   SUM(amount) AS amount
            FROM transactions
            WHERE user_id = :userId
              AND archived_at IS NULL
              AND transaction_date >= :from
              AND transaction_date <= :to
            GROUP BY CAST(date_trunc('month', transaction_date) AS date), transaction_type
            ORDER BY "monthStart", transaction_type
            """, nativeQuery = true)
    List<MonthlyCashFlowTotal> findMonthlyCashFlowTotals(
            @Param("userId") UUID userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    @Query("""
            select tx.account.id as accountId,
                   tx.account.name as accountName,
                   tx.type as type,
                   sum(tx.amount) as amount
            from FinancialTransaction tx
            where tx.user.id = :userId
              and tx.archivedAt is null
              and tx.transactionDate between :from and :to
            group by tx.account.id, tx.account.name, tx.type
            order by tx.account.name asc, tx.type asc
            """)
    List<AccountTransactionTotal> findAccountTotals(
            @Param("userId") UUID userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    @Query("""
            select tx.paymentMode as paymentMode,
                   tx.type as type,
                   sum(tx.amount) as amount
            from FinancialTransaction tx
            where tx.user.id = :userId
              and tx.archivedAt is null
              and tx.paymentMode is not null
              and tx.transactionDate between :from and :to
            group by tx.paymentMode, tx.type
            order by tx.paymentMode asc, tx.type asc
            """)
    List<PaymentModeTransactionTotal> findPaymentModeTotals(
            @Param("userId") UUID userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    @Query(value = """
            select tx.merchant as merchant,
                   sum(tx.amount) as amount,
                   count(tx.id) as transactionCount
            from FinancialTransaction tx
            where tx.user.id = :userId
              and tx.archivedAt is null
              and tx.merchant is not null
              and tx.type = com.luxspend.backend.transaction.TransactionType.EXPENSE
              and tx.transactionDate between :from and :to
            group by tx.merchant
            order by sum(tx.amount) desc, tx.merchant asc
            """,
            countQuery = """
                    select count(distinct tx.merchant)
                    from FinancialTransaction tx
                    where tx.user.id = :userId
                      and tx.archivedAt is null
                      and tx.merchant is not null
                      and tx.type = com.luxspend.backend.transaction.TransactionType.EXPENSE
                      and tx.transactionDate between :from and :to
                    """)
    Page<MerchantTransactionTotal> findMerchantTotals(
            @Param("userId") UUID userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable
    );

    boolean existsByAccount_IdAndUser_Id(UUID accountId, UUID userId);

    boolean existsByCategory_IdAndUser_Id(UUID categoryId, UUID userId);

    interface MonthlyExpenseTotal {
        LocalDate getMonthStart();

        BigDecimal getAmount();
    }

    interface MonthlyCashFlowTotal {
        LocalDate getMonthStart();

        String getType();

        BigDecimal getAmount();
    }

    interface AccountTransactionTotal {
        UUID getAccountId();

        String getAccountName();

        TransactionType getType();

        BigDecimal getAmount();
    }

    interface PaymentModeTransactionTotal {
        PaymentMode getPaymentMode();

        TransactionType getType();

        BigDecimal getAmount();
    }

    interface MerchantTransactionTotal {
        String getMerchant();

        BigDecimal getAmount();

        long getTransactionCount();
    }
}
