package com.luxspend.backend.investment;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvestmentValuationRepository extends JpaRepository<InvestmentValuation, UUID> {

    Optional<InvestmentValuation> findByInvestment_IdAndValuationDate(UUID investmentId, LocalDate valuationDate);

    Page<InvestmentValuation> findAllByInvestment_IdAndUser_Id(
            UUID investmentId,
            UUID userId,
            Pageable pageable
    );

    @Query("""
            select valuation
            from InvestmentValuation valuation
            where valuation.investment.id in :investmentIds
              and valuation.valuationDate = (
                  select max(latest.valuationDate)
                  from InvestmentValuation latest
                  where latest.investment.id = valuation.investment.id
              )
            """)
    List<InvestmentValuation> findLatestForInvestments(
            @Param("investmentIds") List<UUID> investmentIds
    );

    boolean existsByInvestment_IdAndValuationDateBefore(UUID investmentId, LocalDate date);
}
