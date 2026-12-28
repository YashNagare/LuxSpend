package com.luxspend.backend.subscription;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountType;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.subscription.dto.BillPaymentRequest;
import com.luxspend.backend.notification.NotificationService;
import com.luxspend.backend.subscription.dto.SubscriptionRequest;
import com.luxspend.backend.subscription.dto.SubscriptionResponse;
import com.luxspend.backend.transaction.FinancialTransaction;
import com.luxspend.backend.transaction.PaymentMode;
import com.luxspend.backend.transaction.TransactionService;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SubscriptionServiceTest {

    @Test
    void createSubscriptionTrimsNameAndCreatesFirstUpcomingBill() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                userRepository,
                mock(TransactionService.class),
                mock(NotificationService.class)
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        LocalDate dueDate = today.plusDays(10);
        SubscriptionRequest request = new SubscriptionRequest(
                "  Internet  ",
                new BigDecimal("50.00"),
                BillingFrequency.MONTHLY,
                today,
                dueDate
        );
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(subscriptionRepository.saveAndFlush(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(billRepository.findBySubscription_IdAndDueDateAndArchivedAtIsNull(any(), any()))
                .thenReturn(Optional.empty());

        SubscriptionResponse response = service.createSubscription(owner.getId(), request);

        assertEquals("Internet", response.name());
        assertEquals(dueDate, response.nextDueDate());
        assertEquals(SubscriptionStatus.ACTIVE, response.status());
        verify(billRepository).save(any(Bill.class));
        verify(subscriptionRepository).save(any(Subscription.class));
    }

    @Test
    void invalidSubscriptionDatesAreRejectedBeforeLookingUpOwner() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                mock(BillRepository.class),
                userRepository,
                mock(TransactionService.class),
                mock(NotificationService.class)
        );
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createSubscription(UUID.randomUUID(), new SubscriptionRequest(
                        "Internet",
                        new BigDecimal("50.00"),
                        BillingFrequency.MONTHLY,
                        today,
                        today.minusDays(1)
                ))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(userRepository, subscriptionRepository);
    }

    @Test
    void cancellingSubscriptionArchivesFutureBillsAndDismissesTheirReminders() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        NotificationService notificationService = mock(NotificationService.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                mock(UserRepository.class),
                mock(TransactionService.class),
                notificationService
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("50.00"),
                BillingFrequency.MONTHLY,
                today,
                today.plusMonths(1)
        );
        Bill futureBill = new Bill(subscription, new BigDecimal("50.00"), today.plusMonths(1));
        when(subscriptionRepository.findByIdAndUserIdForUpdate(subscription.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription));
        when(billRepository.findAllBySubscription_IdAndDueDateAfterAndPaymentTransactionIsNullAndArchivedAtIsNull(
                subscription.getId(),
                today
        )).thenReturn(List.of(futureBill));

        SubscriptionResponse response = service.changeStatus(
                owner.getId(),
                subscription.getId(),
                SubscriptionStatus.CANCELLED
        );

        assertEquals(SubscriptionStatus.CANCELLED, response.status());
        assertEquals(null, response.nextDueDate());
        assertTrue(futureBill.isArchived());
        verify(billRepository).saveAll(List.of(futureBill));
        verify(notificationService).dismissUnreadBillReminders(owner.getId(), futureBill.getId());
    }

    @Test
    void listSubscriptionsMapsPageAndUsesArchivedFilter() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                mock(BillRepository.class),
                mock(UserRepository.class),
                mock(TransactionService.class),
                mock(NotificationService.class)
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("50.00"),
                BillingFrequency.MONTHLY,
                today,
                today.plusDays(1)
        );
        var pageable = PageRequest.of(0, 10);
        when(subscriptionRepository.findAllByUser_Id(owner.getId(), pageable))
                .thenReturn(new PageImpl<>(List.of(subscription), pageable, 1));

        var response = service.listSubscriptions(owner.getId(), true, pageable);

        assertEquals(1, response.totalElements());
        assertEquals(subscription.getId(), response.items().getFirst().id());
        assertEquals("Internet", response.items().getFirst().name());
        verify(subscriptionRepository).findAllByUser_Id(owner.getId(), pageable);
    }

    @Test
    void updateSubscriptionRefreshesTheUpcomingOccurrence() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                mock(UserRepository.class),
                mock(TransactionService.class),
                mock(NotificationService.class)
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        LocalDate dueDate = today.plusDays(10);
        Subscription subscription = new Subscription(
                owner,
                "Old name",
                new BigDecimal("20.00"),
                BillingFrequency.MONTHLY,
                today,
                dueDate
        );
        Bill upcoming = new Bill(subscription, new BigDecimal("20.00"), dueDate);
        when(subscriptionRepository.findByIdAndUserIdForUpdate(subscription.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription));
        when(billRepository
                .findFirstBySubscription_IdAndDueDateAfterAndPaymentTransactionIsNullAndArchivedAtIsNullOrderByDueDateAsc(
                        subscription.getId(),
                        today
                )).thenReturn(Optional.of(upcoming));
        when(billRepository.findBySubscription_IdAndDueDateAndArchivedAtIsNull(subscription.getId(), dueDate))
                .thenReturn(Optional.empty());

        SubscriptionResponse response = service.updateSubscription(
                owner.getId(),
                subscription.getId(),
                new SubscriptionRequest(
                        "  Updated name ",
                        new BigDecimal("35.00"),
                        BillingFrequency.MONTHLY,
                        today,
                        dueDate
                )
        );

        assertEquals("Updated name", response.name());
        assertEquals(new BigDecimal("35.00"), upcoming.getExpectedAmount());
        assertEquals(dueDate, upcoming.getDueDate());
        verify(billRepository).save(upcoming);
    }

    @Test
    void futureBillPaymentDateIsRejectedBeforeRepositoryAccess() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                mock(UserRepository.class),
                mock(TransactionService.class),
                mock(NotificationService.class)
        );
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        BillPaymentRequest request = new BillPaymentRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("20.00"),
                today.plusDays(1),
                PaymentMode.UPI
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.payBill(UUID.randomUUID(), UUID.randomUUID(), request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(subscriptionRepository, billRepository);
    }

    @Test
    void archivingBillDismissesItsReminderWithoutAdvancingUnrelatedOccurrences() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        NotificationService notificationService = mock(NotificationService.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                mock(UserRepository.class),
                mock(TransactionService.class),
                notificationService
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("20.00"),
                BillingFrequency.MONTHLY,
                today,
                today.plusMonths(3)
        );
        Bill bill = new Bill(subscription, new BigDecimal("20.00"), today.plusMonths(1));
        when(billRepository.findSubscriptionIdByBillIdAndUserId(bill.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription.getId()));
        when(subscriptionRepository.findByIdAndUserIdForUpdate(subscription.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription));
        when(billRepository.findActiveByIdForUpdate(bill.getId(), owner.getId())).thenReturn(Optional.of(bill));

        service.archiveBill(owner.getId(), bill.getId());

        assertTrue(bill.isArchived());
        verify(notificationService).dismissUnreadBillReminders(owner.getId(), bill.getId());
        verify(subscriptionRepository, never()).save(subscription);
    }

    @Test
    void dashboardSummaryNormalizesActiveSubscriptionCostByFrequency() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                mock(UserRepository.class),
                mock(TransactionService.class),
                mock(NotificationService.class)
        );
        UUID userId = java.util.UUID.randomUUID();
        List<SubscriptionRepository.FrequencyAmountTotal> amounts = List.of(
                frequencyTotal(BillingFrequency.DAILY, "12.00"),
                frequencyTotal(BillingFrequency.WEEKLY, "12.00"),
                frequencyTotal(BillingFrequency.MONTHLY, "25.00"),
                frequencyTotal(BillingFrequency.QUARTERLY, "30.00"),
                frequencyTotal(BillingFrequency.HALF_YEARLY, "60.00"),
                frequencyTotal(BillingFrequency.YEARLY, "120.00")
        );
        when(subscriptionRepository.countByUser_IdAndStatusAndArchivedAtIsNull(
                userId,
                SubscriptionStatus.ACTIVE
        )).thenReturn(6L);
        when(subscriptionRepository.findAmountsByFrequency(userId, SubscriptionStatus.ACTIVE)).thenReturn(amounts);

        var summary = service.dashboardSummary(userId);

        assertEquals(6L, summary.activeCount());
        assertEquals(new BigDecimal("472.00"), summary.estimatedMonthlyCost());
        assertTrue(summary.upcomingBills().isEmpty());
    }

    @Test
    void scheduledGenerationCatchesUpAndIsSafeToRerun() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        TransactionService transactionService = mock(TransactionService.class);
        NotificationService notificationService = mock(NotificationService.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                userRepository,
                transactionService,
                notificationService
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate anchor = LocalDate.of(2025, 1, 31);
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("50.00"),
                BillingFrequency.MONTHLY,
                anchor,
                anchor
        );
        Map<LocalDate, Bill> persistedBills = new HashMap<>();
        List<Bill> savedBills = new ArrayList<>();
        when(subscriptionRepository.findIdsByStatusAndArchivedAtIsNull(SubscriptionStatus.ACTIVE))
                .thenReturn(List.of(subscription.getId()));
        when(subscriptionRepository.findActiveByIdForUpdate(
                subscription.getId(),
                SubscriptionStatus.ACTIVE
        )).thenReturn(Optional.of(subscription));
        when(billRepository.findBySubscription_IdAndDueDateAndArchivedAtIsNull(
                any(),
                any()
        )).thenAnswer(invocation -> Optional.ofNullable(persistedBills.get(invocation.<LocalDate>getArgument(1))));
        when(billRepository.save(any(Bill.class))).thenAnswer(invocation -> {
            Bill bill = invocation.getArgument(0);
            persistedBills.put(bill.getDueDate(), bill);
            savedBills.add(bill);
            return bill;
        });

        LocalDate today = LocalDate.of(2025, 4, 15);
        service.generateDueOccurrences(today);
        service.generateDueOccurrences(today);

        assertEquals(
                List.of(
                        LocalDate.of(2025, 1, 31),
                        LocalDate.of(2025, 2, 28),
                        LocalDate.of(2025, 3, 31),
                        LocalDate.of(2025, 4, 30)
                ),
                savedBills.stream().map(Bill::getDueDate).toList()
        );
        assertEquals(LocalDate.of(2025, 4, 30), subscription.getNextDueDate());
        verify(subscriptionRepository, org.mockito.Mockito.times(2)).save(subscription);
    }

    private static SubscriptionRepository.FrequencyAmountTotal frequencyTotal(
            BillingFrequency frequency,
            String amount
    ) {
        SubscriptionRepository.FrequencyAmountTotal total =
                mock(SubscriptionRepository.FrequencyAmountTotal.class);
        when(total.getFrequency()).thenReturn(frequency);
        when(total.getAmount()).thenReturn(new BigDecimal(amount));
        return total;
    }

    @Test
    void identicalPaymentRetryReturnsTheExistingTransaction() {
        PaymentFixture fixture = paidBillFixture();
        BillPaymentRequest request = new BillPaymentRequest(
                fixture.account().getId(),
                fixture.category().getId(),
                new BigDecimal("15.00"),
                fixture.today(),
                PaymentMode.UPI
        );

        var result = fixture.service().payBill(fixture.owner().getId(), fixture.bill().getId(), request);

        assertFalse(result.created());
        assertEquals(BillStatus.PAID, result.bill().status());
        assertEquals(fixture.transaction().getId(), result.transaction().id());
        verify(fixture.transactionService(), never()).createBillPayment(
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void paymentRetryWithDifferentAmountConflicts() {
        PaymentFixture fixture = paidBillFixture();
        BillPaymentRequest request = new BillPaymentRequest(
                fixture.account().getId(),
                fixture.category().getId(),
                new BigDecimal("16.00"),
                fixture.today(),
                PaymentMode.UPI
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> fixture.service().payBill(fixture.owner().getId(), fixture.bill().getId(), request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(fixture.transactionService(), never()).createBillPayment(
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void resumingSubscriptionSkipsPausedOccurrences() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        TransactionService transactionService = mock(TransactionService.class);
        NotificationService notificationService = mock(NotificationService.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                userRepository,
                transactionService,
                notificationService
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        LocalDate anchor = today.minusMonths(2);
        Subscription subscription = new Subscription(
                owner,
                "Internet",
                new BigDecimal("50.00"),
                BillingFrequency.MONTHLY,
                anchor,
                anchor
        );
        subscription.setStatus(SubscriptionStatus.PAUSED);
        List<Bill> savedBills = new ArrayList<>();
        when(subscriptionRepository.findByIdAndUserIdForUpdate(subscription.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription));
        when(billRepository.findBySubscription_IdAndDueDateAndArchivedAtIsNull(
                subscription.getId(),
                BillingFrequency.MONTHLY.nextAfter(anchor, today)
        )).thenReturn(Optional.empty());
        when(billRepository.save(any(Bill.class))).thenAnswer(invocation -> {
            Bill bill = invocation.getArgument(0);
            savedBills.add(bill);
            return bill;
        });

        SubscriptionResponse response = service.changeStatus(
                owner.getId(),
                subscription.getId(),
                SubscriptionStatus.ACTIVE
        );

        LocalDate nextDueDate = BillingFrequency.MONTHLY.nextAfter(anchor, today);
        assertEquals(SubscriptionStatus.ACTIVE, response.status());
        assertEquals(nextDueDate, response.nextDueDate());
        assertEquals(List.of(nextDueDate), savedBills.stream().map(Bill::getDueDate).toList());
        verify(billRepository, never()).findBySubscription_IdAndDueDateAndArchivedAtIsNull(
                subscription.getId(),
                anchor
        );
    }

    @Test
    void billPaymentUsesActualAmountAndCreatesOneLinkedExpense() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        TransactionService transactionService = mock(TransactionService.class);
        NotificationService notificationService = mock(NotificationService.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                userRepository,
                transactionService,
                notificationService
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account account = new Account(owner, "Bank", AccountType.BANK, null, BigDecimal.ZERO);
        Category category = new Category(owner, "Bills", CategoryType.EXPENSE, null);
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        LocalDate anchor = today.plusDays(1);
        Subscription subscription = new Subscription(
                owner,
                "Water",
                new BigDecimal("15.00"),
                BillingFrequency.MONTHLY,
                today,
                anchor
        );
        Bill bill = new Bill(subscription, new BigDecimal("15.00"), today.minusDays(1));
        FinancialTransaction transaction = new FinancialTransaction(
                owner,
                account,
                category,
                TransactionType.EXPENSE,
                new BigDecimal("18.75"),
                "Subscription: Water",
                null,
                today,
                PaymentMode.UPI,
                null
        );
        BillPaymentRequest request = new BillPaymentRequest(
                account.getId(),
                category.getId(),
                new BigDecimal("18.75"),
                today,
                PaymentMode.UPI
        );
        when(billRepository.findSubscriptionIdByBillIdAndUserId(bill.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription.getId()));
        when(subscriptionRepository.findByIdAndUserIdForUpdate(subscription.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription));
        when(billRepository.findActiveByIdForUpdate(bill.getId(), owner.getId())).thenReturn(Optional.of(bill));
        when(transactionService.createBillPayment(
                eq(owner.getId()),
                eq(account.getId()),
                eq(category.getId()),
                eq(new BigDecimal("18.75")),
                eq("Subscription: Water"),
                eq(today),
                eq(PaymentMode.UPI)
        )).thenReturn(transaction);

        var response = service.payBill(owner.getId(), bill.getId(), request);

        assertTrue(response.created());
        assertEquals(new BigDecimal("18.75"), response.bill().paidAmount());
        assertEquals(transaction.getId(), response.bill().transactionId());
        assertEquals(BillStatus.PAID, response.bill().status());
        verify(transactionService).createBillPayment(
                owner.getId(),
                account.getId(),
                category.getId(),
                new BigDecimal("18.75"),
                "Subscription: Water",
                today,
                PaymentMode.UPI
        );
        verify(notificationService).dismissUnreadBillReminders(owner.getId(), bill.getId());
    }

    private static PaymentFixture paidBillFixture() {
        SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        TransactionService transactionService = mock(TransactionService.class);
        NotificationService notificationService = mock(NotificationService.class);
        SubscriptionService service = new SubscriptionService(
                subscriptionRepository,
                billRepository,
                userRepository,
                transactionService,
                notificationService
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account account = new Account(owner, "Bank", AccountType.BANK, null, BigDecimal.ZERO);
        Category category = new Category(owner, "Bills", CategoryType.EXPENSE, null);
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        Subscription subscription = new Subscription(
                owner,
                "Music",
                new BigDecimal("15.00"),
                BillingFrequency.MONTHLY,
                today,
                today
        );
        FinancialTransaction transaction = new FinancialTransaction(
                owner,
                account,
                category,
                TransactionType.EXPENSE,
                new BigDecimal("15.00"),
                "Subscription: Music",
                null,
                today,
                PaymentMode.UPI,
                null
        );
        Bill bill = new Bill(subscription, new BigDecimal("15.00"), today);
        BillPaymentRequest retryRequest = new BillPaymentRequest(
                account.getId(),
                category.getId(),
                new BigDecimal("15.00"),
                today,
                PaymentMode.UPI
        );
        bill.markPaid(transaction, SubscriptionService.hashPaymentRequest(retryRequest));
        when(billRepository.findSubscriptionIdByBillIdAndUserId(bill.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription.getId()));
        when(billRepository.findActiveByIdForUpdate(bill.getId(), owner.getId())).thenReturn(Optional.of(bill));
        when(subscriptionRepository.findByIdAndUserIdForUpdate(subscription.getId(), owner.getId()))
                .thenReturn(Optional.of(subscription));
        return new PaymentFixture(
                service,
                transactionService,
                owner,
                account,
                category,
                subscription,
                bill,
                transaction,
                today
        );
    }

    private record PaymentFixture(
            SubscriptionService service,
            TransactionService transactionService,
            AppUser owner,
            Account account,
            Category category,
            Subscription subscription,
            Bill bill,
            FinancialTransaction transaction,
            LocalDate today
    ) {
    }
}
