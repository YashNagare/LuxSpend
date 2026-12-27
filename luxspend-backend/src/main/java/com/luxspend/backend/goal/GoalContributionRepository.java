package com.luxspend.backend.goal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoalContributionRepository extends JpaRepository<GoalContribution, UUID> {

    Optional<GoalContribution> findByIdAndGoal_IdAndUser_Id(UUID contributionId, UUID goalId, UUID userId);

    Page<GoalContribution> findAllByGoal_IdAndUser_Id(UUID goalId, UUID userId, Pageable pageable);

    @Query("""
            select coalesce(sum(case when entry.type = :contributionType then entry.amount else -entry.amount end), 0.00)
            from GoalContribution entry
            where entry.goal.id = :goalId and entry.user.id = :userId
            """)
    BigDecimal savedAmount(
            @Param("goalId") UUID goalId,
            @Param("userId") UUID userId,
            @Param("contributionType") GoalContributionType contributionType
    );

    @Query("""
            select coalesce(sum(case when entry.type = :contributionType then entry.amount else -entry.amount end), 0.00)
            from GoalContribution entry
            where entry.goal.id = :goalId
              and entry.user.id = :userId
              and entry.contributionDate <= :date
            """)
    BigDecimal savedAmountThroughDate(
            @Param("goalId") UUID goalId,
            @Param("userId") UUID userId,
            @Param("date") LocalDate date,
            @Param("contributionType") GoalContributionType contributionType
    );

    @Query("""
            select entry.goal.id as goalId,
                   sum(case when entry.type = :contributionType then entry.amount else -entry.amount end) as savedAmount
            from GoalContribution entry
            where entry.user.id = :userId
            group by entry.goal.id
            """)
    List<GoalContributionTotal> totalsByUser(
            @Param("userId") UUID userId,
            @Param("contributionType") GoalContributionType contributionType
    );
}
