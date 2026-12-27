package com.luxspend.backend.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
