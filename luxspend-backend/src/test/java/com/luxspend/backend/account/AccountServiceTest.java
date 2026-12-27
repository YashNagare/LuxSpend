package com.luxspend.backend.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.account.dto.AccountResponse;
import com.luxspend.backend.account.dto.CreateAccountRequest;
import com.luxspend.backend.account.dto.UpdateAccountRequest;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class AccountServiceTest {

    @Test
    void cashAccountsRejectNegativeOpeningBalances() {
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        AccountService service = new AccountService(
                accountRepository,
                accountLedgerRepository,
                userRepository
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        UUID.randomUUID(),
                        new CreateAccountRequest("Wallet", AccountType.CASH, null, new BigDecimal("-1.00"))
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(userRepository, never()).findById(any(UUID.class));
        verify(accountRepository, never()).saveAndFlush(any(Account.class));
    }

    @Test
    void accountLookupsAreScopedToTheAuthenticatedOwner() {
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        AccountService service = new AccountService(
                accountRepository,
                accountLedgerRepository,
                userRepository
        );
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        when(accountRepository.findByIdAndUser_Id(accountId, userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.get(userId, accountId)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(accountRepository).findByIdAndUser_Id(accountId, userId);
    }

    @Test
    void accountBalanceCombinesOpeningBalanceWithActiveIncomeAndExpenses() {
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        AccountService service = new AccountService(
                accountRepository,
                accountLedgerRepository,
                userRepository
        );
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account account = new Account(owner, "Bank", AccountType.BANK, null, new BigDecimal("100.00"));
        AccountActivityTotals income = mock(AccountActivityTotals.class);
        AccountActivityTotals expense = mock(AccountActivityTotals.class);
        when(accountRepository.findByIdAndUser_Id(account.getId(), userId)).thenReturn(Optional.of(account));
        when(accountLedgerRepository.findAccountActivityTotals(userId)).thenReturn(List.of(income, expense));
        when(income.getAccountId()).thenReturn(account.getId());
        when(income.getDirection()).thenReturn(LedgerDirection.CREDIT);
        when(income.getAmount()).thenReturn(new BigDecimal("50.00"));
        when(expense.getAccountId()).thenReturn(account.getId());
        when(expense.getDirection()).thenReturn(LedgerDirection.DEBIT);
        when(expense.getAmount()).thenReturn(new BigDecimal("20.00"));

        var response = service.get(userId, account.getId());

        assertEquals(new BigDecimal("130.00"), response.balance());
    }

    @Test
    void openingBalanceCannotChangeAfterFinancialActivityExists() {
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        AccountService service = new AccountService(
                accountRepository,
                accountLedgerRepository,
                userRepository
        );
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account account = new Account(owner, "Bank", AccountType.BANK, null, new BigDecimal("100.00"));
        when(accountRepository.findByIdAndUser_Id(account.getId(), userId)).thenReturn(Optional.of(account));
        when(accountLedgerRepository.existsByAccount_IdAndUser_Id(account.getId(), userId)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.update(
                        userId,
                        account.getId(),
                        new UpdateAccountRequest(
                                "Bank",
                                AccountType.BANK,
                                null,
                                new BigDecimal("200.00")
                        )
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void transferDebitAndCreditPreserveConsolidatedBalance() {
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        AccountService service = new AccountService(
                accountRepository,
                accountLedgerRepository,
                userRepository
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account source = new Account(owner, "Source", AccountType.BANK, null, new BigDecimal("100.00"));
        Account destination = new Account(owner, "Destination", AccountType.CASH, null, new BigDecimal("25.00"));
        AccountActivityTotals sourceActivity = mock(AccountActivityTotals.class);
        AccountActivityTotals destinationActivity = mock(AccountActivityTotals.class);
        when(accountRepository.findAllByUser_IdAndArchivedAtIsNullOrderByNameAsc(owner.getId()))
                .thenReturn(List.of(destination, source));
        when(accountLedgerRepository.findAccountActivityTotals(owner.getId()))
                .thenReturn(List.of(sourceActivity, destinationActivity));
        when(sourceActivity.getAccountId()).thenReturn(source.getId());
        when(sourceActivity.getDirection()).thenReturn(LedgerDirection.DEBIT);
        when(sourceActivity.getAmount()).thenReturn(new BigDecimal("30.00"));
        when(destinationActivity.getAccountId()).thenReturn(destination.getId());
        when(destinationActivity.getDirection()).thenReturn(LedgerDirection.CREDIT);
        when(destinationActivity.getAmount()).thenReturn(new BigDecimal("30.00"));

        List<AccountResponse> accounts = service.list(owner.getId(), false);

        BigDecimal consolidatedBalance = accounts.stream()
                .map(AccountResponse::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("70.00"), accounts.stream()
                .filter(account -> account.id().equals(source.getId()))
                .findFirst().orElseThrow().balance());
        assertEquals(new BigDecimal("55.00"), accounts.stream()
                .filter(account -> account.id().equals(destination.getId()))
                .findFirst().orElseThrow().balance());
        assertEquals(new BigDecimal("125.00"), consolidatedBalance);
    }
}
