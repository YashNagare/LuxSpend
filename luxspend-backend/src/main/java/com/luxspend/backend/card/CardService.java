package com.luxspend.backend.card;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.card.dto.CardRequest;
import com.luxspend.backend.card.dto.CardResponse;
import com.luxspend.backend.notification.NotificationService;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CardService {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal PERCENTAGE_MULTIPLIER = new BigDecimal("100");
    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "issuer", "nickname", "cardType", "dueDayOfMonth", "createdAt"
    );

    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public CardService(
            CardRepository cardRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<CardResponse> list(UUID userId, boolean includeArchived, Pageable pageable) {
        validatePageable(pageable);
        var cards = includeArchived
                ? cardRepository.findAllByUser_Id(userId, pageable)
                : cardRepository.findAllByUser_IdAndArchivedAtIsNull(userId, pageable);
        return new PageResponse<>(
                cards.getContent().stream().map(CardService::toResponse).toList(),
                cards.getNumber(),
                cards.getSize(),
                cards.getTotalElements(),
                cards.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public CardResponse get(UUID userId, UUID cardId) {
        return toResponse(findOwnedCard(userId, cardId));
    }

    @Transactional
    public CardResponse create(UUID userId, CardRequest request) {
        validateCardFields(request);
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Card card = cardRepository.saveAndFlush(new Card(
                user,
                request.issuer().trim(),
                request.nickname().trim(),
                request.cardType(),
                request.lastFourDigits(),
                request.billingCycleDay(),
                request.dueDayOfMonth(),
                request.creditLimit(),
                request.outstandingAmount()
        ));
        return toResponse(card);
    }

    @Transactional
    public CardResponse update(UUID userId, UUID cardId, CardRequest request) {
        validateCardFields(request);
        Card card = findActiveForUpdate(userId, cardId);
        boolean dueDateChanged = !Objects.equals(card.getCardType(), request.cardType())
                || !Objects.equals(card.getDueDayOfMonth(), request.dueDayOfMonth());
        boolean outstandingCleared = card.getCardType() == CardType.CREDIT
                && request.outstandingAmount() != null
                && request.outstandingAmount().signum() == 0;
        if (dueDateChanged || outstandingCleared) {
            notificationService.dismissUnreadCardReminders(userId, cardId);
        }
        card.update(
                request.issuer().trim(),
                request.nickname().trim(),
                request.cardType(),
                request.lastFourDigits(),
                request.billingCycleDay(),
                request.dueDayOfMonth(),
                request.creditLimit(),
                request.outstandingAmount()
        );
        cardRepository.saveAndFlush(card);
        return toResponse(card);
    }

    @Transactional
    public void archive(UUID userId, UUID cardId) {
        findActiveForUpdate(userId, cardId).archive(Instant.now());
        notificationService.dismissUnreadCardReminders(userId, cardId);
    }

    private Card findOwnedCard(UUID userId, UUID cardId) {
        return cardRepository.findByIdAndUser_Id(cardId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Card not found."));
    }

    private Card findActiveForUpdate(UUID userId, UUID cardId) {
        return cardRepository.findActiveByIdAndUserIdForUpdate(cardId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Card not found."));
    }

    private static void validateCardFields(CardRequest request) {
        if (request.cardType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Card type is required.");
        }
        if (request.lastFourDigits() != null && !request.lastFourDigits().matches("\\d{4}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Last four digits must contain four numbers.");
        }
        if (request.cardType() == CardType.CREDIT) {
            if (request.billingCycleDay() == null
                    || request.billingCycleDay() < 1
                    || request.billingCycleDay() > 31
                    || request.dueDayOfMonth() == null
                    || request.dueDayOfMonth() < 1
                    || request.dueDayOfMonth() > 31
                    || request.creditLimit() == null
                    || request.creditLimit().signum() <= 0
                    || request.outstandingAmount() == null
                    || request.outstandingAmount().signum() < 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Credit cards require statement and due days, a positive limit, and a nonnegative outstanding amount."
                );
            }
            return;
        }
        if (request.billingCycleDay() != null
                || request.dueDayOfMonth() != null
                || request.creditLimit() != null
                || request.outstandingAmount() != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debit cards cannot have credit-cycle, limit, or outstanding fields."
            );
        }
    }

    private static CardResponse toResponse(Card card) {
        boolean credit = card.getCardType() == CardType.CREDIT;
        LocalDate nextDueDate = credit
                ? CardDueDate.nextDueDate(card.getDueDayOfMonth(), LocalDate.now(FINANCIAL_ZONE))
                : null;
        BigDecimal utilization = credit
                ? card.getOutstandingAmount().multiply(PERCENTAGE_MULTIPLIER)
                        .divide(card.getCreditLimit(), 2, RoundingMode.HALF_UP)
                : null;
        return new CardResponse(
                card.getId(),
                card.getIssuer(),
                card.getNickname(),
                card.getCardType(),
                card.getLastFourDigits(),
                card.getBillingCycleDay(),
                card.getDueDayOfMonth(),
                nextDueDate,
                card.getCreditLimit(),
                card.getOutstandingAmount(),
                utilization,
                card.getCurrency(),
                card.getCreatedAt(),
                card.getUpdatedAt(),
                card.getArchivedAt()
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
