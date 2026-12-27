package com.luxspend.backend.goal;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoalRepository extends JpaRepository<Goal, UUID> {

    Page<Goal> findAllByUser_IdAndArchivedAtIsNull(UUID userId, Pageable pageable);

    Page<Goal> findAllByUser_Id(UUID userId, Pageable pageable);

    Optional<Goal> findByIdAndUser_Id(UUID goalId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select goal
            from Goal goal
            where goal.id = :goalId and goal.user.id = :userId and goal.archivedAt is null
            """)
    Optional<Goal> findActiveByIdAndUserIdForUpdate(
            @Param("goalId") UUID goalId,
            @Param("userId") UUID userId
    );
}
