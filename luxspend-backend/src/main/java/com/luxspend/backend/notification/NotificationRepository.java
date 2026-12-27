package com.luxspend.backend.notification;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findAllByUser_IdAndDismissedAtIsNull(UUID userId, Pageable pageable);

    Page<Notification> findAllByUser_IdAndTypeAndDismissedAtIsNull(
            UUID userId,
            NotificationType type,
            Pageable pageable
    );

    Page<Notification> findAllByUser_Id(UUID userId, Pageable pageable);

    Page<Notification> findAllByUser_IdAndType(UUID userId, NotificationType type, Pageable pageable);

    Optional<Notification> findByIdAndUser_IdAndDismissedAtIsNull(UUID notificationId, UUID userId);

    long countByUser_IdAndReadAtIsNullAndDismissedAtIsNull(UUID userId);

    @Modifying
    @Query(value = """
            INSERT INTO notifications (
                id, user_id, type, title, message, bill_id, card_id, due_date, deduplication_key, created_at
            )
            VALUES (
                :id, :userId, :type, :title, :message, :billId, :cardId, :dueDate, :deduplicationKey, :createdAt
            )
            ON CONFLICT (user_id, deduplication_key) DO NOTHING
            """, nativeQuery = true)
    void insertReminderIfAbsent(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("type") String type,
            @Param("title") String title,
            @Param("message") String message,
            @Param("billId") UUID billId,
            @Param("cardId") UUID cardId,
            @Param("dueDate") LocalDate dueDate,
            @Param("deduplicationKey") String deduplicationKey,
            @Param("createdAt") OffsetDateTime createdAt
    );

    @Modifying
    @Query("""
            update Notification notification
            set notification.readAt = :readAt
            where notification.user.id = :userId
              and notification.readAt is null
              and notification.dismissedAt is null
            """)
    void markUnreadAsRead(@Param("userId") UUID userId, @Param("readAt") Instant readAt);

    @Modifying
    @Query("""
            update Notification notification
            set notification.dismissedAt = :dismissedAt
            where notification.user.id = :userId
              and notification.bill.id = :billId
              and notification.readAt is null
              and notification.dismissedAt is null
            """)
    void dismissUnreadBillReminders(
            @Param("userId") UUID userId,
            @Param("billId") UUID billId,
            @Param("dismissedAt") Instant dismissedAt
    );

    @Modifying
    @Query("""
            update Notification notification
            set notification.dismissedAt = :dismissedAt
            where notification.user.id = :userId
              and notification.card.id = :cardId
              and notification.readAt is null
              and notification.dismissedAt is null
            """)
    void dismissUnreadCardReminders(
            @Param("userId") UUID userId,
            @Param("cardId") UUID cardId,
            @Param("dismissedAt") Instant dismissedAt
    );
}
