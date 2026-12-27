package com.luxspend.backend.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountLedgerEntry;
import com.luxspend.backend.account.AccountLedgerRepository;
import com.luxspend.backend.account.AccountRepository;
import com.luxspend.backend.account.AccountType;
import com.luxspend.backend.account.LedgerDirection;
import com.luxspend.backend.transfer.dto.TransferRequest;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

class TransferServiceTest {

    @Test
    void creationPostsOneDebitAndOneCreditLedgerEntry() {
        TransferRepository transferRepository = mock(TransferRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TransferService service = new TransferService(
                transferRepository,
                accountRepository,
                accountLedgerRepository,
                userRepository,
                jdbcTemplate
        );
        UUID userId = UUID.randomUUID();
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account source = new Account(owner, "Source", AccountType.BANK, null, BigDecimal.ZERO);
        Account destination = new Account(owner, "Destination", AccountType.CASH, null, BigDecimal.ZERO);
        TransferRequest request = request(
                source.getId(),
                destination.getId(),
                LocalDate.now(ZoneId.of("Asia/Kolkata"))
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<TransferService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new TransferService.IdempotencyRecord(hashRequest(request), null));
        when(userRepository.findById(userId)).thenReturn(Optional.of(owner));
        when(accountRepository.findByIdAndUser_Id(source.getId(), userId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdAndUser_Id(destination.getId(), userId))
                .thenReturn(Optional.of(destination));
        when(transferRepository.saveAndFlush(any(Transfer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        doAnswer(invocation -> {
            List<AccountLedgerEntry> entries = invocation.getArgument(0);
            assertEquals(2, entries.size());
            assertEquals(LedgerDirection.DEBIT, entries.get(0).getDirection());
            assertEquals(source.getId(), entries.get(0).getAccount().getId());
            assertEquals(LedgerDirection.CREDIT, entries.get(1).getDirection());
            assertEquals(destination.getId(), entries.get(1).getAccount().getId());
            entries.forEach(entry -> {
                assertEquals(request.amount(), entry.getAmount());
                assertEquals(request.transferDate(), entry.getEntryDate());
            });
            return entries;
        }).when(accountLedgerRepository).saveAll(any());

        TransferService.TransferCreation result = service.create(userId, "create-key", request);

        assertTrue(result.created());
        assertEquals(source.getId(), result.transfer().sourceAccountId());
        assertEquals(destination.getId(), result.transfer().destinationAccountId());
        verify(accountLedgerRepository).saveAll(any());
    }

    @Test
    void transferCannotMoveMoneyWithinTheSameAccount() {
        TransferRepository transferRepository = mock(TransferRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TransferService service = new TransferService(
                transferRepository,
                accountRepository,
                accountLedgerRepository,
                userRepository,
                jdbcTemplate
        );
        UUID accountId = UUID.randomUUID();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        UUID.randomUUID(),
                        "attempt-1",
                        request(accountId, accountId, LocalDate.now(ZoneId.of("Asia/Kolkata")))
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void transferRejectsNonpositiveAmountsBeforeCreatingIdempotencyRecord() {
        TransferRepository transferRepository = mock(TransferRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TransferService service = new TransferService(
                transferRepository,
                accountRepository,
                accountLedgerRepository,
                userRepository,
                jdbcTemplate
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        UUID.randomUUID(),
                        "attempt-amount",
                        new TransferRequest(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                BigDecimal.ZERO,
                                LocalDate.now(ZoneId.of("Asia/Kolkata")),
                                "Transfer"
                        )
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void updateKeepsBothLedgerLegsInSyncWithTransfer() {
        TransferRepository transferRepository = mock(TransferRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TransferService service = new TransferService(
                transferRepository,
                accountRepository,
                accountLedgerRepository,
                userRepository,
                jdbcTemplate
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account oldSource = new Account(owner, "Old source", AccountType.BANK, null, BigDecimal.ZERO);
        Account oldDestination = new Account(owner, "Old destination", AccountType.BANK, null, BigDecimal.ZERO);
        Account newSource = new Account(owner, "New source", AccountType.BANK, null, BigDecimal.ZERO);
        Account newDestination = new Account(owner, "New destination", AccountType.CASH, null, BigDecimal.ZERO);
        Transfer transfer = new Transfer(
                owner,
                oldSource,
                oldDestination,
                new BigDecimal("10.00"),
                LocalDate.of(2026, 12, 1),
                "Old transfer"
        );
        List<AccountLedgerEntry> entries = List.of(
                AccountLedgerEntry.forTransfer(
                        owner,
                        oldSource,
                        transfer,
                        LedgerDirection.DEBIT,
                        transfer.getAmount(),
                        transfer.getTransferDate()
                ),
                AccountLedgerEntry.forTransfer(
                        owner,
                        oldDestination,
                        transfer,
                        LedgerDirection.CREDIT,
                        transfer.getAmount(),
                        transfer.getTransferDate()
                )
        );
        TransferRequest update = new TransferRequest(
                newSource.getId(),
                newDestination.getId(),
                new BigDecimal("35.25"),
                LocalDate.of(2026, 12, 20),
                "Updated transfer"
        );
        when(transferRepository.findByIdAndUser_IdAndArchivedAtIsNull(transfer.getId(), owner.getId()))
                .thenReturn(Optional.of(transfer));
        when(accountRepository.findByIdAndUser_Id(newSource.getId(), owner.getId()))
                .thenReturn(Optional.of(newSource));
        when(accountRepository.findByIdAndUser_Id(newDestination.getId(), owner.getId()))
                .thenReturn(Optional.of(newDestination));
        when(accountLedgerRepository.findAllByTransfer_IdAndUser_Id(transfer.getId(), owner.getId()))
                .thenReturn(entries);

        var response = service.update(owner.getId(), transfer.getId(), update);

        assertEquals(newSource.getId(), response.sourceAccountId());
        assertEquals(newDestination.getId(), response.destinationAccountId());
        assertEquals(update.amount(), response.amount());
        assertEquals(newSource.getId(), entries.get(0).getAccount().getId());
        assertEquals(LedgerDirection.DEBIT, entries.get(0).getDirection());
        assertEquals(newDestination.getId(), entries.get(1).getAccount().getId());
        assertEquals(LedgerDirection.CREDIT, entries.get(1).getDirection());
        entries.forEach(entry -> {
            assertEquals(update.amount(), entry.getAmount());
            assertEquals(update.transferDate(), entry.getEntryDate());
        });
        verify(accountLedgerRepository).saveAll(entries);
    }

    @Test
    void archivingTransferArchivesBothLedgerEntries() {
        TransferRepository transferRepository = mock(TransferRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TransferService service = new TransferService(
                transferRepository,
                accountRepository,
                accountLedgerRepository,
                userRepository,
                jdbcTemplate
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account source = new Account(owner, "Source", AccountType.BANK, null, BigDecimal.ZERO);
        Account destination = new Account(owner, "Destination", AccountType.CASH, null, BigDecimal.ZERO);
        Transfer transfer = new Transfer(
                owner,
                source,
                destination,
                new BigDecimal("25.00"),
                LocalDate.now(ZoneId.of("Asia/Kolkata")),
                "Move funds"
        );
        List<AccountLedgerEntry> entries = List.of(
                AccountLedgerEntry.forTransfer(
                        owner, source, transfer, LedgerDirection.DEBIT, transfer.getAmount(), transfer.getTransferDate()
                ),
                AccountLedgerEntry.forTransfer(
                        owner,
                        destination,
                        transfer,
                        LedgerDirection.CREDIT,
                        transfer.getAmount(),
                        transfer.getTransferDate()
                )
        );
        when(transferRepository.findByIdAndUser_IdAndArchivedAtIsNull(transfer.getId(), owner.getId()))
                .thenReturn(Optional.of(transfer));
        when(accountLedgerRepository.findAllByTransfer_IdAndUser_Id(transfer.getId(), owner.getId()))
                .thenReturn(entries);

        service.archive(owner.getId(), transfer.getId());

        assertNotNull(transfer.getArchivedAt());
        entries.forEach(entry -> assertNotNull(entry.getArchivedAt()));
    }

    @Test
    void identicalIdempotencyRetryReturnsExistingTransferWithoutCreatingAnother() {
        TransferRepository transferRepository = mock(TransferRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TransferService service = new TransferService(
                transferRepository,
                accountRepository,
                accountLedgerRepository,
                userRepository,
                jdbcTemplate
        );
        UUID userId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        TransferRequest request = request(sourceId, destinationId, LocalDate.now(ZoneId.of("Asia/Kolkata")));
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account source = new Account(owner, "Source", AccountType.BANK, null, BigDecimal.ZERO);
        Account destination = new Account(owner, "Destination", AccountType.CASH, null, BigDecimal.ZERO);
        Transfer existing = new Transfer(
                owner, source, destination, request.amount(), request.transferDate(), request.description()
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<TransferService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new TransferService.IdempotencyRecord(hashRequest(request), existing.getId()));
        when(transferRepository.findByIdAndUser_Id(existing.getId(), userId)).thenReturn(Optional.of(existing));

        TransferService.TransferCreation result = service.create(userId, "retry-key", request);

        assertFalse(result.created());
        assertEquals(existing.getId(), result.transfer().id());
        verifyNoInteractions(accountRepository, accountLedgerRepository, userRepository);
    }

    @Test
    void idempotencyKeyCannotBeReusedWithDifferentRequest() {
        TransferRepository transferRepository = mock(TransferRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        AccountLedgerRepository accountLedgerRepository = mock(AccountLedgerRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        TransferService service = new TransferService(
                transferRepository,
                accountRepository,
                accountLedgerRepository,
                userRepository,
                jdbcTemplate
        );
        TransferRequest request = request(
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.now(ZoneId.of("Asia/Kolkata"))
        );
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);
        when(jdbcTemplate.queryForObject(
                anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<TransferService.IdempotencyRecord>>any(),
                any(UUID.class),
                anyString()
        )).thenReturn(new TransferService.IdempotencyRecord("0".repeat(64), null));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(UUID.randomUUID(), "retry-key", request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verifyNoInteractions(transferRepository, accountRepository, accountLedgerRepository, userRepository);
    }

    private static TransferRequest request(UUID sourceId, UUID destinationId, LocalDate date) {
        return new TransferRequest(
                sourceId,
                destinationId,
                new BigDecimal("10.00"),
                date,
                "Transfer"
        );
    }

    private static String hashRequest(TransferRequest request) {
        String canonical = String.join("\n",
                request.sourceAccountId().toString(),
                request.destinationAccountId().toString(),
                request.amount().stripTrailingZeros().toPlainString(),
                request.transferDate().toString(),
                request.description().trim()
        );
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
