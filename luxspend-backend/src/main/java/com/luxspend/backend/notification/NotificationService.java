package com.luxspend.backend.notification;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.card.Card;
import com.luxspend.backend.card.CardType;
import com.luxspend.backend.card.CardDueDate;
import com.luxspend.backend.card.CardRepository;
import com.luxspend.backend.notification.dto.NotificationResponse;
import com.luxspend.backend.notification.dto.UnreadNotificationCountResponse;
import com.luxspend.backend.subscription.Bill;
import com.luxspend.backend.subscription.BillRepository;
import com.luxspend.backend.subscription.SubscriptionStatus;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "dueDate", "type");
    private static final int REMINDER_LEAD_DAYS = 3;

    private final NotificationRepository notificationRepository;
    private final BillRepository billRepository;
    private final CardRepository cardRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            BillRepository billRepository,
            CardRepository cardRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.billRepository = billRepository;
        this.cardRepository = cardRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(
            UUID userId,
            NotificationType type,
            boolean includeDismissed,
            Pageable pageable
    ) {
        validatePageable(pageable);
        Page<Notification> notifications;
        if (includeDismissed) {
            notifications = type == null
                    ? notificationRepository.findAllByUser_Id(userId, pageable)
                    : notificationRepository.findAllByUser_IdAndType(userId, type, pageable);
        } else {
            notifications = type == null
                    ? notificationRepository.findAllByUser_IdAndDismissedAtIsNull(userId, pageable)
                    : notificationRepository.findAllByUser_IdAndTypeAndDismissedAtIsNull(userId, type, pageable);
        }
        return new PageResponse<>(
                notifications.getContent().stream().map(NotificationService::toResponse).toList(),
                notifications.getNumber(),
                notifications.getSize(),
                notifications.getTotalElements(),
                notifications.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public UnreadNotificationCountResponse unreadCount(UUID userId) {
        return new UnreadNotificationCountResponse(
                notificationRepository.countByUser_IdAndReadAtIsNullAndDismissedAtIsNull(userId)
        );
    }

    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        Notification notification = findActiveNotification(userId, notificationId);
        notification.markRead(Instant.now());
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notificationRepository.markUnreadAsRead(userId, Instant.now());
    }

    @Transactional
    public void dismiss(UUID userId, UUID notificationId) {
        Notification notification = findActiveNotification(userId, notificationId);
        notification.dismiss(Instant.now());
    }

    @Transactional
    public void dismissUnreadBillReminders(UUID userId, UUID billId) {
        notificationRepository.dismissUnreadBillReminders(userId, billId, Instant.now());
    }

    @Transactional
    public void dismissUnreadCardReminders(UUID userId, UUID cardId) {
        notificationRepository.dismissUnreadCardReminders(userId, cardId, Instant.now());
    }

    @Transactional
    public void generateDueReminders(LocalDate today) {
        List<LocalDate> reminderDates = List.of(today, today.plusDays(REMINDER_LEAD_DAYS));
        for (BillRepository.ReminderCandidate candidate : billRepository.findReminderCandidates(reminderDates)) {
            billRepository.findActiveByIdForUpdate(candidate.getId(), candidate.getUserId())
                    .ifPresent(bill -> createBillReminderIfDue(bill, today));
        }
        for (CardRepository.ReminderCandidate candidate : cardRepository
                .findActiveCreditCardReminderCandidates(CardType.CREDIT)) {
            cardRepository.findActiveByIdAndUserIdForUpdate(candidate.getId(), candidate.getUserId())
                    .ifPresent(card -> createCardReminderIfDue(card, today));
        }
    }

    private void createBillReminderIfDue(Bill bill, LocalDate today) {
        if (bill.isArchived()
                || bill.getPaymentTransaction() != null
                || bill.getSubscription().isArchived()
                || bill.getSubscription().getStatus() != SubscriptionStatus.ACTIVE) {
            return;
        }
        NotificationType type = reminderType(bill.getDueDate(), today);
        if (type == null) {
            return;
        }
        insertReminder(
                bill.getUser().getId(),
                type,
                type == NotificationType.BILL_DUE_TODAY ? "Bill due today" : "Upcoming bill",
                "A subscription bill is due on " + bill.getDueDate() + ".",
                bill.getId(),
                null,
                bill.getDueDate(),
                "bill:" + bill.getId() + ":" + bill.getDueDate() + ":" + type.name()
        );
    }

    private void createCardReminderIfDue(Card card, LocalDate today) {
        if (card.getArchivedAt() != null || card.getOutstandingAmount().signum() == 0) {
            return;
        }
        LocalDate dueDate = CardDueDate.nextDueDate(card.getDueDayOfMonth(), today);
        NotificationType dueReminder = reminderType(dueDate, today);
        if (dueReminder == null) {
            return;
        }
        NotificationType type = dueReminder == NotificationType.BILL_DUE_TODAY
                ? NotificationType.CARD_DUE_TODAY
                : NotificationType.CARD_DUE_SOON;
        insertReminder(
                card.getUser().getId(),
                type,
                dueDate.isEqual(today) ? "Card payment due today" : "Upcoming card payment",
                "A credit card payment is due on " + dueDate + ".",
                null,
                card.getId(),
                dueDate,
                "card:" + card.getId() + ":" + dueDate + ":" + type.name()
        );
    }

    private void insertReminder(
            UUID userId,
            NotificationType type,
            String title,
            String message,
            UUID billId,
            UUID cardId,
            LocalDate dueDate,
            String deduplicationKey
    ) {
        notificationRepository.insertReminderIfAbsent(
                UUID.randomUUID(),
                userId,
                type.name(),
                title,
                message,
                billId,
                cardId,
                dueDate,
                deduplicationKey,
                OffsetDateTime.now(ZoneOffset.UTC)
        );
    }

    private Notification findActiveNotification(UUID userId, UUID notificationId) {
        return notificationRepository.findByIdAndUser_IdAndDismissedAtIsNull(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
    }

    private static NotificationType reminderType(LocalDate dueDate, LocalDate today) {
        if (dueDate.isEqual(today)) {
            return NotificationType.BILL_DUE_TODAY;
        }
        if (dueDate.isEqual(today.plusDays(REMINDER_LEAD_DAYS))) {
            return NotificationType.BILL_DUE_SOON;
        }
        return null;
    }

    private static NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getBill() == null ? null : notification.getBill().getId(),
                notification.getCard() == null ? null : notification.getCard().getId(),
                notification.getDueDate(),
                notification.getCreatedAt(),
                notification.getReadAt(),
                notification.getDismissedAt()
        );
    }

    private static void validatePageable(Pageable pageable) {
        if (pageable.getPageSize() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must not exceed 100.");
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field.");
            }
        }
    }
}
