package com.luxspend.backend.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.luxspend.backend.card.Card;
import com.luxspend.backend.card.CardRepository;
import com.luxspend.backend.card.CardType;
import com.luxspend.backend.subscription.Bill;
import com.luxspend.backend.subscription.BillRepository;
import com.luxspend.backend.subscription.BillingFrequency;
import com.luxspend.backend.subscription.Subscription;
import com.luxspend.backend.subscription.SubscriptionStatus;
import com.luxspend.backend.user.AppUser;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

    @Test
    void listingMapsNotificationFieldsAndReadDismissOperationsAreIdempotent() {
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationService service = new NotificationService(
                notificationRepository,
                mock(BillRepository.class),
                mock(CardRepository.class)
        );
        AppUser owner = owner();
        UUID notificationId = UUID.randomUUID();
        LocalDate dueDate = LocalDate.of(2026, 4, 10);
        Instant createdAt = Instant.parse("2026-04-01T00:00:00Z");
        Notification notification = new Notification();
        ReflectionTestUtils.setField(notification, "id", notificationId);
        ReflectionTestUtils.setField(notification, "user", owner);
        ReflectionTestUtils.setField(notification, "type", NotificationType.BILL_DUE_TODAY);
        ReflectionTestUtils.setField(notification, "title", "Bill due today");
        ReflectionTestUtils.setField(notification, "message", "Internet bill is due.");
        ReflectionTestUtils.setField(notification, "dueDate", dueDate);
        ReflectionTestUtils.setField(notification, "createdAt", createdAt);
        when(notificationRepository.findByIdAndUser_IdAndDismissedAtIsNull(notificationId, owner.getId()))
                .thenReturn(Optional.of(notification));
        when(notificationRepository.findAllByUser_Id(owner.getId(), PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(notification), PageRequest.of(0, 20), 1));

        service.markRead(owner.getId(), notificationId);
        Instant readAt = notification.getReadAt();
        service.markRead(owner.getId(), notificationId);
        service.dismiss(owner.getId(), notificationId);
        Instant dismissedAt = notification.getDismissedAt();
        service.dismiss(owner.getId(), notificationId);
        var page = service.list(owner.getId(), null, true, PageRequest.of(0, 20));

        assertNotNull(readAt);
        assertEquals(readAt, notification.getReadAt());
        assertNotNull(dismissedAt);
        assertEquals(dismissedAt, notification.getDismissedAt());
        assertEquals(notificationId, page.items().getFirst().id());
        assertEquals(NotificationType.BILL_DUE_TODAY, page.items().getFirst().type());
        assertEquals("Bill due today", page.items().getFirst().title());
        assertEquals("Internet bill is due.", page.items().getFirst().message());
        assertEquals(dueDate, page.items().getFirst().dueDate());
        assertEquals(createdAt, page.items().getFirst().createdAt());
        assertEquals(readAt, page.items().getFirst().readAt());
        assertEquals(dismissedAt, page.items().getFirst().dismissedAt());
    }

    @Test
    void filteredListingAndBulkOperationsUseTheRequestedOwnerAndType() {
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationService service = new NotificationService(
                notificationRepository,
                mock(BillRepository.class),
                mock(CardRepository.class)
        );
        UUID userId = UUID.randomUUID();
        NotificationType type = NotificationType.BILL_DUE_SOON;
        var pageable = PageRequest.of(0, 20, Sort.by("dueDate"));
        when(notificationRepository.findAllByUser_IdAndTypeAndDismissedAtIsNull(userId, type, pageable))
                .thenReturn(Page.empty(pageable));
        when(notificationRepository.countByUser_IdAndReadAtIsNullAndDismissedAtIsNull(userId)).thenReturn(3L);

        var page = service.list(userId, type, false, pageable);
        var unreadCount = service.unreadCount(userId);
        service.markAllRead(userId);
        service.dismissUnreadBillReminders(userId, UUID.randomUUID());
        service.dismissUnreadCardReminders(userId, UUID.randomUUID());

        assertEquals(0, page.totalElements());
        assertEquals(3L, unreadCount.count());
        verify(notificationRepository).markUnreadAsRead(eq(userId), any());
        verify(notificationRepository).dismissUnreadBillReminders(eq(userId), any(UUID.class), any());
        verify(notificationRepository).dismissUnreadCardReminders(eq(userId), any(UUID.class), any());
    }

    @Test
    void listingRejectsOversizedPagesAndUnsupportedSortFields() {
        NotificationService service = new NotificationService(
                mock(NotificationRepository.class),
                mock(BillRepository.class),
                mock(CardRepository.class)
        );

        ResponseStatusException oversized = org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class,
                () -> service.list(UUID.randomUUID(), null, false, PageRequest.of(0, 101))
        );
        ResponseStatusException unsupportedSort = org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class,
                () -> service.list(
                        UUID.randomUUID(),
                        null,
                        false,
                        PageRequest.of(0, 20, Sort.by("message"))
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, oversized.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, unsupportedSort.getStatusCode());
    }

    @Test
    void billRemindersAreGeneratedThreeDaysBeforeAndOnDueDate() {
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        CardRepository cardRepository = mock(CardRepository.class);
        NotificationService service = new NotificationService(
                notificationRepository,
                billRepository,
                cardRepository
        );
        AppUser owner = owner();
        LocalDate today = LocalDate.of(2026, 4, 10);
        Bill dueSoon = bill(owner, today.plusDays(3));
        Bill dueToday = bill(owner, today);
        BillRepository.ReminderCandidate dueSoonCandidate = billCandidate(dueSoon.getId(), owner.getId());
        BillRepository.ReminderCandidate dueTodayCandidate = billCandidate(dueToday.getId(), owner.getId());
        when(billRepository.findReminderCandidates(List.of(today, today.plusDays(3))))
                .thenReturn(List.of(dueSoonCandidate, dueTodayCandidate));
        when(billRepository.findActiveByIdForUpdate(dueSoon.getId(), owner.getId()))
                .thenReturn(Optional.of(dueSoon));
        when(billRepository.findActiveByIdForUpdate(dueToday.getId(), owner.getId()))
                .thenReturn(Optional.of(dueToday));
        when(cardRepository.findActiveCreditCardReminderCandidates(CardType.CREDIT)).thenReturn(List.of());

        service.generateDueReminders(today);

        verify(notificationRepository, times(1)).insertReminderIfAbsent(
                any(UUID.class),
                eq(owner.getId()),
                eq(NotificationType.BILL_DUE_SOON.name()),
                eq("Upcoming bill"),
                eq("A subscription bill is due on " + dueSoon.getDueDate() + "."),
                eq(dueSoon.getId()),
                nullable(UUID.class),
                eq(dueSoon.getDueDate()),
                eq("bill:" + dueSoon.getId() + ":" + dueSoon.getDueDate() + ":BILL_DUE_SOON"),
                any()
        );
        verify(notificationRepository, times(1)).insertReminderIfAbsent(
                any(UUID.class),
                eq(owner.getId()),
                eq(NotificationType.BILL_DUE_TODAY.name()),
                eq("Bill due today"),
                eq("A subscription bill is due on " + dueToday.getDueDate() + "."),
                eq(dueToday.getId()),
                nullable(UUID.class),
                eq(dueToday.getDueDate()),
                eq("bill:" + dueToday.getId() + ":" + dueToday.getDueDate() + ":BILL_DUE_TODAY"),
                any()
        );
    }

    @Test
    void cardReminderUsesCreditCardDueDayAndSkipsZeroOutstanding() {
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        CardRepository cardRepository = mock(CardRepository.class);
        NotificationService service = new NotificationService(
                notificationRepository,
                billRepository,
                cardRepository
        );
        AppUser owner = owner();
        LocalDate today = LocalDate.of(2026, 4, 10);
        Card dueSoon = card(owner, new BigDecimal("25.00"));
        Card zeroBalance = card(owner, BigDecimal.ZERO);
        CardRepository.ReminderCandidate dueSoonCandidate = cardCandidate(dueSoon.getId(), owner.getId());
        CardRepository.ReminderCandidate zeroBalanceCandidate = cardCandidate(zeroBalance.getId(), owner.getId());
        when(billRepository.findReminderCandidates(List.of(today, today.plusDays(3)))).thenReturn(List.of());
        when(cardRepository.findActiveCreditCardReminderCandidates(CardType.CREDIT))
                .thenReturn(List.of(dueSoonCandidate, zeroBalanceCandidate));
        when(cardRepository.findActiveByIdAndUserIdForUpdate(dueSoon.getId(), owner.getId()))
                .thenReturn(Optional.of(dueSoon));
        when(cardRepository.findActiveByIdAndUserIdForUpdate(zeroBalance.getId(), owner.getId()))
                .thenReturn(Optional.of(zeroBalance));

        service.generateDueReminders(today);

        verify(notificationRepository).insertReminderIfAbsent(
                any(UUID.class),
                eq(owner.getId()),
                eq(NotificationType.CARD_DUE_SOON.name()),
                eq("Upcoming card payment"),
                eq("A credit card payment is due on " + today.plusDays(3) + "."),
                nullable(UUID.class),
                eq(dueSoon.getId()),
                eq(today.plusDays(3)),
                eq("card:" + dueSoon.getId() + ":" + today.plusDays(3) + ":CARD_DUE_SOON"),
                any()
        );
        verify(notificationRepository, times(1)).insertReminderIfAbsent(
                any(UUID.class),
                any(UUID.class),
                any(String.class),
                any(String.class),
                any(String.class),
                nullable(UUID.class),
                nullable(UUID.class),
                any(LocalDate.class),
                any(String.class),
                any()
        );
    }

    @Test
    void pausedSubscriptionDoesNotGenerateBillReminder() {
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        CardRepository cardRepository = mock(CardRepository.class);
        NotificationService service = new NotificationService(
                notificationRepository,
                billRepository,
                cardRepository
        );
        AppUser owner = owner();
        LocalDate today = LocalDate.of(2026, 4, 10);
        Bill bill = bill(owner, today);
        bill.getSubscription().setStatus(SubscriptionStatus.PAUSED);
        BillRepository.ReminderCandidate candidate = billCandidate(bill.getId(), owner.getId());
        when(billRepository.findReminderCandidates(List.of(today, today.plusDays(3))))
                .thenReturn(List.of(candidate));
        when(billRepository.findActiveByIdForUpdate(bill.getId(), owner.getId())).thenReturn(Optional.of(bill));
        when(cardRepository.findActiveCreditCardReminderCandidates(CardType.CREDIT)).thenReturn(List.of());

        service.generateDueReminders(today);

        verify(notificationRepository, org.mockito.Mockito.never()).insertReminderIfAbsent(
                any(UUID.class),
                any(UUID.class),
                any(String.class),
                any(String.class),
                any(String.class),
                nullable(UUID.class),
                nullable(UUID.class),
                any(LocalDate.class),
                any(String.class),
                any()
        );
    }

    private static BillRepository.ReminderCandidate billCandidate(UUID id, UUID userId) {
        BillRepository.ReminderCandidate candidate = mock(BillRepository.ReminderCandidate.class);
        when(candidate.getId()).thenReturn(id);
        when(candidate.getUserId()).thenReturn(userId);
        return candidate;
    }

    private static CardRepository.ReminderCandidate cardCandidate(UUID id, UUID userId) {
        CardRepository.ReminderCandidate candidate = mock(CardRepository.ReminderCandidate.class);
        when(candidate.getId()).thenReturn(id);
        when(candidate.getUserId()).thenReturn(userId);
        return candidate;
    }

    private static Bill bill(AppUser owner, LocalDate dueDate) {
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("20.00"),
                BillingFrequency.MONTHLY,
                dueDate.minusMonths(1),
                dueDate.minusMonths(1)
        );
        return new Bill(subscription, new BigDecimal("20.00"), dueDate);
    }

    private static Card card(AppUser owner, BigDecimal outstandingAmount) {
        return new Card(
                owner,
                "Bank",
                "Credit",
                CardType.CREDIT,
                null,
                5,
                13,
                new BigDecimal("500.00"),
                outstandingAmount
        );
    }

    private static AppUser owner() {
        return new AppUser("owner@example.test", "Owner", "password-hash");
    }
}
