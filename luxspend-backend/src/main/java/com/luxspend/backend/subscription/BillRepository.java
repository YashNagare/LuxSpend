package com.luxspend.backend.subscription;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface BillRepository extends JpaRepository<Bill, UUID>, JpaSpecificationExecutor<Bill> {

    @Query("""
            select b.subscription.id from Bill b
            where b.id = :billId and b.user.id = :userId and b.archivedAt is null
            """)
    Optional<UUID> findSubscriptionIdByBillIdAndUserId(
            @Param("billId") UUID billId,
            @Param("userId") UUID userId
    );

    Optional<Bill> findByIdAndUser_IdAndArchivedAtIsNull(UUID billId, UUID userId);

    List<Bill> findTop5ByUser_IdAndDueDateGreaterThanEqualAndPaymentTransactionIsNullAndArchivedAtIsNullOrderByDueDateAsc(
            UUID userId,
            LocalDate dueDate
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from Bill b
            where b.id = :billId and b.user.id = :userId and b.archivedAt is null
            """)
    Optional<Bill> findActiveByIdForUpdate(
            @Param("billId") UUID billId,
            @Param("userId") UUID userId
    );

    Optional<Bill> findBySubscription_IdAndDueDateAndArchivedAtIsNull(UUID subscriptionId, LocalDate dueDate);

    Optional<Bill> findFirstBySubscription_IdAndDueDateAfterAndPaymentTransactionIsNullAndArchivedAtIsNullOrderByDueDateAsc(
            UUID subscriptionId,
            LocalDate dueDate
    );

    java.util.List<Bill> findAllBySubscription_IdAndDueDateAfterAndPaymentTransactionIsNullAndArchivedAtIsNull(
            UUID subscriptionId,
            LocalDate dueDate
    );

    boolean existsByPaymentTransaction_IdAndUser_Id(UUID transactionId, UUID userId);

    @Query("""
            select bill.id as id, bill.user.id as userId
            from Bill bill
            where bill.dueDate in :dueDates
              and bill.paymentTransaction is null
              and bill.archivedAt is null
            """)
    List<ReminderCandidate> findReminderCandidates(@Param("dueDates") List<LocalDate> dueDates);

    interface ReminderCandidate {
        UUID getId();

        UUID getUserId();
    }
}
