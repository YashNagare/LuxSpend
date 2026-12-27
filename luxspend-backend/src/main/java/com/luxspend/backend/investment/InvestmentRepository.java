package com.luxspend.backend.investment;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvestmentRepository extends JpaRepository<Investment, UUID> {

    Page<Investment> findAllByUser_IdAndArchivedAtIsNull(UUID userId, Pageable pageable);

    Page<Investment> findAllByUser_Id(UUID userId, Pageable pageable);

    Optional<Investment> findByIdAndUser_Id(UUID investmentId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select investment
            from Investment investment
            where investment.id = :investmentId
              and investment.user.id = :userId
              and investment.archivedAt is null
            """)
    Optional<Investment> findActiveByIdAndUserIdForUpdate(
            @Param("investmentId") UUID investmentId,
            @Param("userId") UUID userId
    );

    @Query(value = """
            SELECT i.asset_type AS "assetType",
                   i.invested_amount AS "investedAmount",
                   latest.current_value AS "currentValue"
            FROM investments i
            LEFT JOIN LATERAL (
                SELECT valuation.current_value
                FROM investment_valuations valuation
                WHERE valuation.investment_id = i.id
                ORDER BY valuation.valuation_date DESC
                LIMIT 1
            ) latest ON TRUE
            WHERE i.user_id = :userId
              AND i.archived_at IS NULL
            """, nativeQuery = true)
    List<InvestmentPortfolioRow> findActivePortfolioRows(@Param("userId") UUID userId);

    interface InvestmentPortfolioRow {
        String getAssetType();

        BigDecimal getInvestedAmount();

        BigDecimal getCurrentValue();
    }
}
