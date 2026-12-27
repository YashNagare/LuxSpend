package com.luxspend.backend.subscription;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Page<Subscription> findAllByUser_IdAndArchivedAtIsNull(UUID userId, Pageable pageable);

    Page<Subscription> findAllByUser_Id(UUID userId, Pageable pageable);

    long countByUser_IdAndStatusAndArchivedAtIsNull(UUID userId, SubscriptionStatus status);

    @Query("""
            select subscription.frequency as frequency, sum(subscription.amount) as amount
            from Subscription subscription
            where subscription.user.id = :userId
              and subscription.status = :status
              and subscription.archivedAt is null
            group by subscription.frequency
            """)
    List<FrequencyAmountTotal> findAmountsByFrequency(
            @Param("userId") UUID userId,
            @Param("status") SubscriptionStatus status
    );

    Optional<Subscription> findByIdAndUser_IdAndArchivedAtIsNull(UUID subscriptionId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscription s where s.id = :subscriptionId and s.user.id = :userId")
    Optional<Subscription> findByIdAndUserIdForUpdate(
            @Param("subscriptionId") UUID subscriptionId,
            @Param("userId") UUID userId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from Subscription s
            where s.id = :subscriptionId and s.status = :status and s.archivedAt is null
            """)
    Optional<Subscription> findActiveByIdForUpdate(
            @Param("subscriptionId") UUID subscriptionId,
            @Param("status") SubscriptionStatus status
    );

    @Query("select s.id from Subscription s where s.status = :status and s.archivedAt is null")
    List<UUID> findIdsByStatusAndArchivedAtIsNull(@Param("status") SubscriptionStatus status);

    interface FrequencyAmountTotal {
        BillingFrequency getFrequency();

        java.math.BigDecimal getAmount();
    }
}
