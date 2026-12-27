package com.luxspend.backend.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.card.dto.CardRequest;
import com.luxspend.backend.notification.NotificationService;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class CardServiceTest {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");

    @Test
    void dueDateClampsToShortMonthAndRestoresConfiguredDay() {
        assertEquals(
                LocalDate.of(2025, 2, 28),
                CardDueDate.nextDueDate(31, LocalDate.of(2025, 2, 1))
        );
        assertEquals(
                LocalDate.of(2025, 3, 31),
                CardDueDate.nextDueDate(31, LocalDate.of(2025, 3, 1))
        );
        assertEquals(
                LocalDate.of(2025, 2, 28),
                CardDueDate.nextDueDate(31, LocalDate.of(2025, 2, 28))
        );
    }

    @Test
    void creditCardMayRecordOverLimitOutstandingAndCalculatesUtilization() {
        CardRepository cardRepository = mock(CardRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CardService service = new CardService(cardRepository, userRepository, mock(NotificationService.class));
        UUID userId = UUID.randomUUID();
        AppUser owner = owner();
        when(userRepository.findById(userId)).thenReturn(Optional.of(owner));
        when(cardRepository.saveAndFlush(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(userId, new CardRequest(
                "  Bank  ",
                "  Rewards  ",
                CardType.CREDIT,
                "0042",
                25,
                31,
                new BigDecimal("500.00"),
                new BigDecimal("600.00")
        ));

        assertEquals("Bank", response.issuer());
        assertEquals("Rewards", response.nickname());
        assertEquals("0042", response.lastFourDigits());
        assertEquals(new BigDecimal("120.00"), response.utilizationPercent());
        assertEquals(
                CardDueDate.nextDueDate(31, LocalDate.now(FINANCIAL_ZONE)),
                response.nextDueDate()
        );
        verify(cardRepository).saveAndFlush(any(Card.class));
    }

    @Test
    void clearingOutstandingDismissesUnreadCardReminders() {
        CardRepository cardRepository = mock(CardRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        NotificationService notificationService = mock(NotificationService.class);
        CardService service = new CardService(cardRepository, userRepository, notificationService);
        AppUser owner = owner();
        Card card = new Card(
                owner,
                "Bank",
                "Rewards",
                CardType.CREDIT,
                null,
                25,
                5,
                new BigDecimal("500.00"),
                new BigDecimal("100.00")
        );
        when(cardRepository.findActiveByIdAndUserIdForUpdate(card.getId(), owner.getId()))
                .thenReturn(Optional.of(card));
        when(cardRepository.saveAndFlush(card)).thenReturn(card);

        service.update(owner.getId(), card.getId(), new CardRequest(
                "Bank",
                "Rewards",
                CardType.CREDIT,
                null,
                25,
                5,
                new BigDecimal("500.00"),
                BigDecimal.ZERO
        ));

        verify(notificationService).dismissUnreadCardReminders(owner.getId(), card.getId());
    }

    @Test
    void debitCardsHaveNoCreditCycleOrBalanceFields() {
        CardRepository cardRepository = mock(CardRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CardService service = new CardService(cardRepository, userRepository, mock(NotificationService.class));
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(owner()));
        when(cardRepository.saveAndFlush(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(userId, new CardRequest(
                "Bank",
                "Daily account",
                CardType.DEBIT,
                null,
                null,
                null,
                null,
                null
        ));

        assertNull(response.nextDueDate());
        assertNull(response.creditLimit());
        assertNull(response.outstandingAmount());
        assertNull(response.utilizationPercent());
    }

    @Test
    void debitCardCannotSetCreditOnlyFields() {
        CardRepository cardRepository = mock(CardRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CardService service = new CardService(cardRepository, userRepository, mock(NotificationService.class));
        UUID userId = UUID.randomUUID();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(userId, new CardRequest(
                        "Bank",
                        "Debit",
                        CardType.DEBIT,
                        null,
                        null,
                        12,
                        null,
                        null
                ))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(cardRepository, userRepository);
    }

    @Test
    void foreignOrArchivedCardCannotBeUpdated() {
        CardRepository cardRepository = mock(CardRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        CardService service = new CardService(cardRepository, userRepository, mock(NotificationService.class));
        UUID userId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();
        when(cardRepository.findActiveByIdAndUserIdForUpdate(cardId, userId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.update(userId, cardId, new CardRequest(
                        "Bank",
                        "Credit",
                        CardType.CREDIT,
                        null,
                        20,
                        10,
                        new BigDecimal("1000.00"),
                        BigDecimal.ZERO
                ))
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(cardRepository, never()).saveAndFlush(any(Card.class));
    }

    private static AppUser owner() {
        return new AppUser("owner@example.test", "Owner", "password-hash");
    }
}
