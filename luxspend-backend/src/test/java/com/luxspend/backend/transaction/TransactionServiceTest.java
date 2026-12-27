package com.luxspend.backend.transaction;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountLedgerRepository;
import com.luxspend.backend.account.AccountRepository;
import com.luxspend.backend.account.AccountType;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryRepository;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.subscription.BillRepository;
import com.luxspend.backend.transaction.dto.TransactionRequest;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransactionServiceTest {

    @Test
    void futureDatedTransactionsAreRejectedBeforePersistence() {
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        TransactionService service = new TransactionService(
                transactionRepository,
                accountLedgerRepository,
                accountRepository,
                categoryRepository,
                userRepository,
                billRepository
        );
        TransactionRequest request = request(LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(UUID.randomUUID(), request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(userRepository, never()).findById(org.mockito.ArgumentMatchers.any());
        verify(transactionRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void expenseCannotUseAnIncomeCategory() {
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        TransactionService service = new TransactionService(
                transactionRepository,
                accountLedgerRepository,
                accountRepository,
                categoryRepository,
                userRepository,
                billRepository
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account account = new Account(owner, "Bank", AccountType.BANK, null, BigDecimal.ZERO);
        Category category = new Category(owner, "Salary", CategoryType.INCOME, null);
        UUID userId = owner.getId();
        TransactionRequest request = request(
                LocalDate.now(ZoneId.of("Asia/Kolkata")),
                account.getId(),
                category.getId()
        );
        when(userRepository.findById(userId)).thenReturn(Optional.of(owner));
        when(accountRepository.findByIdAndUser_Id(account.getId(), userId)).thenReturn(Optional.of(account));
        when(categoryRepository.findByIdAndUser_Id(category.getId(), userId)).thenReturn(Optional.of(category));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(userId, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(transactionRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void transactionCreationCannotUseAnotherUsersAccount() {
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        TransactionService service = new TransactionService(
                transactionRepository,
                accountLedgerRepository,
                accountRepository,
                categoryRepository,
                userRepository,
                billRepository
        );
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(
                new AppUser("owner@example.test", "Owner", "password-hash")
        ));
        when(accountRepository.findByIdAndUser_Id(accountId, userId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(userId, request(LocalDate.now(ZoneId.of("Asia/Kolkata")), accountId))
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(categoryRepository, never()).findByIdAndUser_Id(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void billPaymentTransactionsCannotBeEditedOrArchivedDirectly() {
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BillRepository billRepository = mock(BillRepository.class);
        TransactionService service = new TransactionService(
                transactionRepository,
                accountLedgerRepository,
                accountRepository,
                categoryRepository,
                userRepository,
                billRepository
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account account = new Account(owner, "Bank", AccountType.BANK, null, BigDecimal.ZERO);
        Category category = new Category(owner, "Bills", CategoryType.EXPENSE, null);
        FinancialTransaction transaction = new FinancialTransaction(
                owner,
                account,
                category,
                TransactionType.EXPENSE,
                new BigDecimal("10.00"),
                "Subscription: Internet",
                null,
                LocalDate.now(ZoneId.of("Asia/Kolkata")),
                PaymentMode.UPI,
                null
        );
        when(transactionRepository.findByIdAndUser_IdAndArchivedAtIsNull(transaction.getId(), owner.getId()))
                .thenReturn(Optional.of(transaction));
        when(billRepository.existsByPaymentTransaction_IdAndUser_Id(transaction.getId(), owner.getId()))
                .thenReturn(true);

        ResponseStatusException updateException = assertThrows(
                ResponseStatusException.class,
                () -> service.update(
                        owner.getId(),
                        transaction.getId(),
                        request(LocalDate.now(ZoneId.of("Asia/Kolkata")))
                )
        );
        ResponseStatusException archiveException = assertThrows(
                ResponseStatusException.class,
                () -> service.archive(owner.getId(), transaction.getId())
        );

        assertEquals(HttpStatus.CONFLICT, updateException.getStatusCode());
        assertEquals(HttpStatus.CONFLICT, archiveException.getStatusCode());
        verify(accountLedgerRepository, never()).findByTransaction_IdAndUser_Id(
                transaction.getId(),
                owner.getId()
        );
    }

    private static TransactionRequest request(LocalDate date) {
        return request(date, UUID.randomUUID(), UUID.randomUUID());
    }

    private static TransactionRequest request(LocalDate date, UUID accountId) {
        return request(date, accountId, UUID.randomUUID());
    }

    private static TransactionRequest request(LocalDate date, UUID accountId, UUID categoryId) {
        return new TransactionRequest(
                accountId,
                categoryId,
                TransactionType.EXPENSE,
                new BigDecimal("10.00"),
                "Lunch",
                null,
                date,
                PaymentMode.UPI,
                null
        );
    }
}
