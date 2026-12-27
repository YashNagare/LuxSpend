package com.luxspend.backend.subscription;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.subscription.dto.BillPaymentRequest;
import com.luxspend.backend.subscription.dto.BillPaymentResponse;
import com.luxspend.backend.subscription.dto.BillResponse;
import com.luxspend.backend.subscription.dto.SubscriptionRequest;
import com.luxspend.backend.subscription.dto.SubscriptionDashboardSummary;
import com.luxspend.backend.subscription.dto.SubscriptionResponse;
import com.luxspend.backend.notification.NotificationService;
import com.luxspend.backend.transaction.FinancialTransaction;
import com.luxspend.backend.transaction.TransactionService;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SubscriptionService {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> SUBSCRIPTION_SORT_FIELDS = Set.of(
            "name", "amount", "startDate", "createdAt"
    );
    private static final Set<String> BILL_SORT_FIELDS = Set.of("dueDate", "expectedAmount", "createdAt");

    private final SubscriptionRepository subscriptionRepository;
    private final BillRepository billRepository;
    private final UserRepository userRepository;
    private final TransactionService transactionService;
    private final NotificationService notificationService;

    public SubscriptionService(
            SubscriptionRepository subscriptionRepository,
            BillRepository billRepository,
            UserRepository userRepository,
            TransactionService transactionService,
            NotificationService notificationService
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.billRepository = billRepository;
        this.userRepository = userRepository;
        this.transactionService = transactionService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SubscriptionResponse> listSubscriptions(
            UUID userId,
            boolean includeArchived,
            Pageable pageable
    ) {
        validatePageable(pageable, SUBSCRIPTION_SORT_FIELDS);
        Page<Subscription> page = includeArchived
                ? subscriptionRepository.findAllByUser_Id(userId, pageable)
                : subscriptionRepository.findAllByUser_IdAndArchivedAtIsNull(userId, pageable);
        return new PageResponse<>(
                page.getContent().stream().map(SubscriptionService::toResponse).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public SubscriptionDashboardSummary dashboardSummary(UUID userId) {
        long activeCount = subscriptionRepository.countByUser_IdAndStatusAndArchivedAtIsNull(
                userId,
                SubscriptionStatus.ACTIVE
        );
        BigDecimal monthlyCost = subscriptionRepository
                .findAmountsByFrequency(userId, SubscriptionStatus.ACTIVE)
                .stream()
                .map(SubscriptionService::monthlyCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDate today = today();
        List<BillResponse> upcomingBills = billRepository
                .findTop5ByUser_IdAndDueDateGreaterThanEqualAndPaymentTransactionIsNullAndArchivedAtIsNullOrderByDueDateAsc(
                        userId,
                        today
                )
                .stream()
                .map(bill -> toBillResponse(bill, today))
                .toList();
        return new SubscriptionDashboardSummary(activeCount, monthlyCost, upcomingBills);
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse getSubscription(UUID userId, UUID subscriptionId) {
        Subscription subscription = findOwnedSubscription(userId, subscriptionId);
        return toResponse(subscription);
    }

    @Transactional
    public SubscriptionResponse createSubscription(UUID userId, SubscriptionRequest request) {
        validateSubscriptionDates(request.startDate(), request.firstDueDate());
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Subscription subscription = subscriptionRepository.saveAndFlush(new Subscription(
                user,
                request.name().trim(),
                request.amount(),
                request.frequency(),
                request.startDate(),
                request.firstDueDate()
        ));
        generateOccurrences(subscription, today());
        return toResponse(subscription);
    }

    @Transactional
    public SubscriptionResponse updateSubscription(
            UUID userId,
            UUID subscriptionId,
            SubscriptionRequest request
    ) {
        validateSubscriptionDates(request.startDate(), request.firstDueDate());
        Subscription subscription = findForUpdate(userId, subscriptionId);
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A cancelled subscription cannot be edited.");
        }

        LocalDate today = today();
        LocalDate nextDueDate = request.frequency().firstAfter(request.firstDueDate(), today);
        subscription.update(
                request.name().trim(),
                request.amount(),
                request.frequency(),
                request.startDate(),
                request.firstDueDate(),
                nextDueDate
        );

        if (subscription.getStatus() == SubscriptionStatus.ACTIVE) {
            Bill upcoming = billRepository
                    .findFirstBySubscription_IdAndDueDateAfterAndPaymentTransactionIsNullAndArchivedAtIsNullOrderByDueDateAsc(
                            subscriptionId,
                            today
                    )
                    .orElse(null);
            while (billRepository.findBySubscription_IdAndDueDateAndArchivedAtIsNull(
                    subscriptionId,
                    nextDueDate
            ).map(bill -> bill.getPaymentTransaction() != null).orElse(false)) {
                nextDueDate = request.frequency().nextAfter(request.firstDueDate(), nextDueDate);
                subscription.advanceTo(nextDueDate);
            }
            if (upcoming == null) {
                billRepository.save(new Bill(subscription, request.amount(), nextDueDate));
            } else {
                if (!Objects.equals(upcoming.getDueDate(), nextDueDate)) {
                    notificationService.dismissUnreadBillReminders(userId, upcoming.getId());
                }
                upcoming.updateFutureOccurrence(nextDueDate, request.amount());
                billRepository.save(upcoming);
            }
        }
        return toResponse(subscription);
    }

    @Transactional
    public SubscriptionResponse changeStatus(
            UUID userId,
            UUID subscriptionId,
            SubscriptionStatus requestedStatus
    ) {
        Subscription subscription = findForUpdate(userId, subscriptionId);
        if (requestedStatus == subscription.getStatus()) {
            return toResponse(subscription);
        }
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A cancelled subscription cannot be reactivated.");
        }
        if (requestedStatus == SubscriptionStatus.CANCELLED) {
            subscription.setStatus(SubscriptionStatus.CANCELLED);
            archiveFutureOccurrences(subscription, today());
        } else if (requestedStatus == SubscriptionStatus.PAUSED) {
            subscription.setStatus(SubscriptionStatus.PAUSED);
            archiveFutureOccurrences(subscription, today());
        } else if (subscription.getStatus() == SubscriptionStatus.PAUSED) {
            LocalDate today = today();
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            LocalDate nextDueDate = subscription.getFrequency()
                    .firstAfter(subscription.getRecurrenceAnchorDate(), today);
            subscription.advanceTo(nextDueDate);
            generateOccurrences(subscription, today);
        }
        return toResponse(subscription);
    }

    @Transactional
    public void archiveSubscription(UUID userId, UUID subscriptionId) {
        Subscription subscription = findForUpdate(userId, subscriptionId);
        archiveFutureOccurrences(subscription, today());
        subscription.archive(Instant.now());
    }

    @Transactional(readOnly = true)
    public PageResponse<BillResponse> listBills(
            UUID userId,
            LocalDate from,
            LocalDate to,
            Pageable pageable
    ) {
        validateDateRange(from, to);
        validatePageable(pageable, BILL_SORT_FIELDS);
        Specification<Bill> specification = (root, query, builder) -> builder.and(
                builder.equal(root.get("user").get("id"), userId),
                builder.isNull(root.get("archivedAt"))
        );
        if (from != null) {
            specification = specification.and((root, query, builder) -> builder.greaterThanOrEqualTo(
                    root.get("dueDate"),
                    from
            ));
        }
        if (to != null) {
            specification = specification.and((root, query, builder) -> builder.lessThanOrEqualTo(
                    root.get("dueDate"),
                    to
            ));
        }
        Page<Bill> page = billRepository.findAll(specification, pageable);
        LocalDate today = today();
        return new PageResponse<>(
                page.getContent().stream().map(bill -> toBillResponse(bill, today)).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public BillResponse getBill(UUID userId, UUID billId) {
        Bill bill = billRepository.findByIdAndUser_IdAndArchivedAtIsNull(billId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found."));
        return toBillResponse(bill, today());
    }

    @Transactional
    public BillPaymentResponse payBill(UUID userId, UUID billId, BillPaymentRequest request) {
        LocalDate today = today();
        LocalDate paymentDate = request.paymentDate() == null ? today : request.paymentDate();
        if (paymentDate.isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment date cannot be in the future.");
        }

        UUID subscriptionId = billRepository.findSubscriptionIdByBillIdAndUserId(billId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found."));
        Subscription subscription = subscriptionRepository.findByIdAndUserIdForUpdate(
                        subscriptionId,
                        userId
                )
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found."));
        Bill bill = billRepository.findActiveByIdForUpdate(billId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found."));
        var existingTransaction = bill.getPaymentTransaction();
        var amount = request.amount() == null ? bill.getExpectedAmount() : request.amount();
        if (existingTransaction != null) {
            if (!hashPaymentRequest(request).equals(bill.getPaymentRequestHash())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This bill was already paid with different payment details."
                );
            }
            return new BillPaymentResponse(
                    toBillResponse(bill, today),
                    TransactionService.toResponse(existingTransaction),
                    false
            );
        }

        FinancialTransaction transaction = transactionService.createBillPayment(
                userId,
                request.accountId(),
                request.categoryId(),
                amount,
                transactionDescription(subscription.getName()),
                paymentDate,
                request.paymentMode()
        );
        bill.markPaid(transaction, hashPaymentRequest(request));
        notificationService.dismissUnreadBillReminders(userId, billId);
        if (subscription.getStatus() == SubscriptionStatus.ACTIVE
                && !subscription.isArchived()
                && bill.getDueDate().equals(subscription.getNextDueDate())) {
            generateOccurrences(subscription, today);
        }
        return new BillPaymentResponse(
                toBillResponse(bill, today),
                TransactionService.toResponse(transaction),
                true
        );
    }

    @Transactional
    public void archiveBill(UUID userId, UUID billId) {
        UUID subscriptionId = billRepository.findSubscriptionIdByBillIdAndUserId(billId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found."));
        Subscription subscription = subscriptionRepository.findByIdAndUserIdForUpdate(
                        subscriptionId,
                        userId
                )
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found."));
        Bill bill = billRepository.findActiveByIdForUpdate(billId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bill not found."));
        bill.archive(Instant.now());
        notificationService.dismissUnreadBillReminders(userId, billId);
        if (subscription.getStatus() == SubscriptionStatus.ACTIVE
                && !subscription.isArchived()
                && bill.getDueDate().equals(subscription.getNextDueDate())) {
            subscription.advanceTo(subscription.getFrequency()
                    .nextAfter(subscription.getRecurrenceAnchorDate(), bill.getDueDate()));
            generateOccurrences(subscription, today());
        }
    }

    @Transactional
    public void generateDueOccurrences(LocalDate today) {
        List<UUID> subscriptionIds = subscriptionRepository
                .findIdsByStatusAndArchivedAtIsNull(SubscriptionStatus.ACTIVE);
        for (UUID subscriptionId : subscriptionIds) {
            subscriptionRepository.findActiveByIdForUpdate(subscriptionId, SubscriptionStatus.ACTIVE)
                    .ifPresent(subscription -> generateOccurrences(subscription, today));
        }
    }

    private void generateOccurrences(Subscription subscription, LocalDate today) {
        while (true) {
            LocalDate dueDate = subscription.getNextDueDate();
            Bill existing = billRepository
                    .findBySubscription_IdAndDueDateAndArchivedAtIsNull(subscription.getId(), dueDate)
                    .orElse(null);
            boolean paid = existing != null && existing.getPaymentTransaction() != null;
            if (dueDate.isAfter(today) && !paid) {
                if (existing == null) {
                    billRepository.save(new Bill(subscription, subscription.getAmount(), dueDate));
                }
                break;
            }
            if (existing == null) {
                billRepository.save(new Bill(subscription, subscription.getAmount(), dueDate));
            }
            subscription.advanceTo(subscription.getFrequency()
                    .nextAfter(subscription.getRecurrenceAnchorDate(), dueDate));
        }
        subscriptionRepository.save(subscription);
    }

    private void archiveFutureOccurrences(Subscription subscription, LocalDate today) {
        List<Bill> futureBills = billRepository
                .findAllBySubscription_IdAndDueDateAfterAndPaymentTransactionIsNullAndArchivedAtIsNull(
                        subscription.getId(),
                        today
                );
        Instant now = Instant.now();
        futureBills.forEach(bill -> bill.archive(now));
        billRepository.saveAll(futureBills);
        UUID userId = subscription.getUser().getId();
        futureBills.forEach(bill -> notificationService.dismissUnreadBillReminders(userId, bill.getId()));
    }

    private Subscription findOwnedSubscription(UUID userId, UUID subscriptionId) {
        return subscriptionRepository.findByIdAndUser_IdAndArchivedAtIsNull(subscriptionId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found."));
    }

    private Subscription findForUpdate(UUID userId, UUID subscriptionId) {
        Subscription subscription = subscriptionRepository.findByIdAndUserIdForUpdate(subscriptionId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found."));
        if (subscription.isArchived()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found.");
        }
        return subscription;
    }

    private static SubscriptionResponse toResponse(Subscription subscription) {
        LocalDate nextDueDate = subscription.getStatus() == SubscriptionStatus.ACTIVE && !subscription.isArchived()
                ? subscription.getNextDueDate()
                : null;
        return new SubscriptionResponse(
                subscription.getId(),
                subscription.getName(),
                subscription.getAmount(),
                subscription.getFrequency(),
                subscription.getStartDate(),
                subscription.getRecurrenceAnchorDate(),
                nextDueDate,
                subscription.getStatus(),
                subscription.getCurrency(),
                subscription.getCreatedAt(),
                subscription.getUpdatedAt(),
                subscription.getArchivedAt()
        );
    }

    private static BigDecimal monthlyCost(SubscriptionRepository.FrequencyAmountTotal total) {
        BigDecimal amount = total.getAmount();
        return switch (total.getFrequency()) {
            case DAILY -> amount.multiply(BigDecimal.valueOf(365))
                    .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
            case WEEKLY -> amount.multiply(BigDecimal.valueOf(52))
                    .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
            case MONTHLY -> amount.setScale(2, RoundingMode.HALF_UP);
            case QUARTERLY -> amount.divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
            case HALF_YEARLY -> amount.divide(BigDecimal.valueOf(6), 2, RoundingMode.HALF_UP);
            case YEARLY -> amount.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
        };
    }

    private static BillResponse toBillResponse(Bill bill, LocalDate today) {
        FinancialTransaction transaction = bill.getPaymentTransaction();
        return new BillResponse(
                bill.getId(),
                bill.getSubscription().getId(),
                bill.getSubscription().getName(),
                bill.getDueDate(),
                bill.getExpectedAmount(),
                bill.getPaidAmount(),
                bill.statusOn(today),
                transaction == null ? null : transaction.getId(),
                bill.getCreatedAt(),
                bill.getArchivedAt()
        );
    }

    static String hashPaymentRequest(BillPaymentRequest request) {
        String amount = request.amount() == null ? "" : request.amount().stripTrailingZeros().toPlainString();
        String canonical = String.join("\n",
                request.accountId().toString(),
                request.categoryId().toString(),
                amount,
                request.paymentDate() == null ? "" : request.paymentDate().toString(),
                request.paymentMode() == null ? "" : request.paymentMode().name()
        );
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    private static String transactionDescription(String subscriptionName) {
        return "Subscription: " + subscriptionName;
    }

    private static void validateSubscriptionDates(LocalDate startDate, LocalDate firstDueDate) {
        if (firstDueDate.isBefore(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "First due date cannot precede the start date.");
        }
    }

    private static void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The start date must not follow the end date.");
        }
    }

    private static void validatePageable(Pageable pageable, Set<String> sortableFields) {
        if (pageable.getPageSize() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must not exceed 100.");
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!sortableFields.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field.");
            }
        }
    }

    private static LocalDate today() {
        return LocalDate.now(FINANCIAL_ZONE);
    }
}
