package com.luxspend.backend.transfer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountLedgerEntry;
import com.luxspend.backend.account.AccountLedgerRepository;
import com.luxspend.backend.account.AccountRepository;
import com.luxspend.backend.account.LedgerDirection;
import com.luxspend.backend.transfer.dto.TransferRequest;
import com.luxspend.backend.transfer.dto.TransferResponse;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransferService {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> SORTABLE_FIELDS = Set.of("transferDate", "createdAt", "amount", "description");
    private static final RowMapper<IdempotencyRecord> IDEMPOTENCY_ROW_MAPPER = (resultSet, rowNumber) ->
            new IdempotencyRecord(resultSet.getString("request_hash"), resultSet.getObject("transfer_id", UUID.class));

    private final TransferRepository transferRepository;
    private final AccountRepository accountRepository;
    private final AccountLedgerRepository accountLedgerRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;

    public TransferService(
            TransferRepository transferRepository,
            AccountRepository accountRepository,
            AccountLedgerRepository accountLedgerRepository,
            UserRepository userRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.transferRepository = transferRepository;
        this.accountRepository = accountRepository;
        this.accountLedgerRepository = accountLedgerRepository;
        this.userRepository = userRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<TransferResponse> list(UUID userId, Pageable pageable) {
        validatePageable(pageable);
        var page = transferRepository.findAllByUser_IdAndArchivedAtIsNull(userId, pageable);
        return new PageResponse<>(
                page.getContent().stream().map(TransferService::toResponse).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public TransferResponse get(UUID userId, UUID transferId) {
        return toResponse(findOwnedTransfer(userId, transferId));
    }

    @Transactional
    public TransferCreation create(UUID userId, String idempotencyKey, TransferRequest request) {
        validateIdempotencyKey(idempotencyKey);
        validateRequest(request);
        String normalizedKey = idempotencyKey.trim();
        String requestHash = hashRequest(request);
        int inserted = jdbcTemplate.update("""
                INSERT INTO transfer_idempotency (user_id, idempotency_key, request_hash, created_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (user_id, idempotency_key) DO NOTHING
                """, userId, normalizedKey, requestHash, OffsetDateTime.now(ZoneOffset.UTC));
        IdempotencyRecord existing = jdbcTemplate.queryForObject("""
                SELECT request_hash, transfer_id
                FROM transfer_idempotency
                WHERE user_id = ? AND idempotency_key = ?
                FOR UPDATE
                """, IDEMPOTENCY_ROW_MAPPER, userId, normalizedKey);
        if (existing == null) {
            throw new IllegalStateException("Idempotency record was not available after insertion.");
        }
        if (!existing.requestHash().equals(requestHash)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This idempotency key was already used with a different transfer request."
            );
        }
        if (existing.transferId() != null) {
            Transfer existingTransfer = transferRepository.findByIdAndUser_Id(existing.transferId(), userId)
                    .orElseThrow(() -> new IllegalStateException("Idempotency record references a missing transfer."));
            return new TransferCreation(toResponse(existingTransfer), false);
        }
        if (inserted == 0) {
            throw new IllegalStateException("An incomplete idempotency record was found.");
        }

        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Account source = findActiveAccount(userId, request.sourceAccountId());
        Account destination = findActiveAccount(userId, request.destinationAccountId());
        if (source.getId().equals(destination.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination accounts must differ.");
        }

        Transfer transfer = transferRepository.saveAndFlush(new Transfer(
                user,
                source,
                destination,
                request.amount(),
                request.transferDate(),
                request.description().trim()
        ));
        accountLedgerRepository.saveAll(List.of(
                AccountLedgerEntry.forTransfer(
                        user, source, transfer, LedgerDirection.DEBIT, request.amount(), request.transferDate()
                ),
                AccountLedgerEntry.forTransfer(
                        user, destination, transfer, LedgerDirection.CREDIT, request.amount(), request.transferDate()
                )
        ));
        int linked = jdbcTemplate.update("""
                UPDATE transfer_idempotency
                SET transfer_id = ?
                WHERE user_id = ? AND idempotency_key = ? AND transfer_id IS NULL
                """, transfer.getId(), userId, normalizedKey);
        if (linked != 1) {
            throw new IllegalStateException("Unable to link idempotency key to its transfer.");
        }
        return new TransferCreation(toResponse(transfer), true);
    }

    @Transactional
    public TransferResponse update(UUID userId, UUID transferId, TransferRequest request) {
        validateRequest(request);
        Transfer transfer = findOwnedTransfer(userId, transferId);
        Account source = findActiveAccount(userId, request.sourceAccountId());
        Account destination = findActiveAccount(userId, request.destinationAccountId());
        if (source.getId().equals(destination.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination accounts must differ.");
        }
        List<AccountLedgerEntry> entries = findLedgerEntries(userId, transferId);
        transfer.update(source, destination, request.amount(), request.transferDate(), request.description().trim());
        updateLedgerEntries(entries, source, destination, request.amount(), request.transferDate());
        accountLedgerRepository.saveAll(entries);
        return toResponse(transfer);
    }

    @Transactional
    public void archive(UUID userId, UUID transferId) {
        Transfer transfer = findOwnedTransfer(userId, transferId);
        Instant now = Instant.now();
        transfer.archive(now);
        findLedgerEntries(userId, transferId).forEach(entry -> entry.archive(now));
    }

    private List<AccountLedgerEntry> findLedgerEntries(UUID userId, UUID transferId) {
        List<AccountLedgerEntry> entries = accountLedgerRepository.findAllByTransfer_IdAndUser_Id(transferId, userId);
        if (entries.size() != 2) {
            throw new IllegalStateException("Transfer must have exactly two account ledger entries.");
        }
        return entries;
    }

    private static void updateLedgerEntries(
            List<AccountLedgerEntry> entries,
            Account source,
            Account destination,
            BigDecimal amount,
            LocalDate transferDate
    ) {
        boolean sourceUpdated = false;
        boolean destinationUpdated = false;
        for (AccountLedgerEntry entry : entries) {
            if (entry.getDirection() == LedgerDirection.DEBIT && !sourceUpdated) {
                entry.update(source, LedgerDirection.DEBIT, amount, transferDate);
                sourceUpdated = true;
            } else if (entry.getDirection() == LedgerDirection.CREDIT && !destinationUpdated) {
                entry.update(destination, LedgerDirection.CREDIT, amount, transferDate);
                destinationUpdated = true;
            } else {
                throw new IllegalStateException("Transfer ledger entry points to an unexpected account.");
            }
        }
        if (!sourceUpdated || !destinationUpdated) {
            throw new IllegalStateException("Transfer ledger entries do not match its accounts.");
        }
    }

    private Account findActiveAccount(UUID userId, UUID accountId) {
        Account account = accountRepository.findByIdAndUser_Id(accountId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        if (account.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived accounts cannot receive transfers.");
        }
        return account;
    }

    private Transfer findOwnedTransfer(UUID userId, UUID transferId) {
        return transferRepository.findByIdAndUser_IdAndArchivedAtIsNull(transferId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transfer not found."));
    }

    private static void validateRequest(TransferRequest request) {
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Transfer amount must be greater than zero.");
        }
        if (request.transferDate().isAfter(LocalDate.now(FINANCIAL_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Transfer date cannot be in the future.");
        }
        if (request.sourceAccountId().equals(request.destinationAccountId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination accounts must differ.");
        }
    }

    private static void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must contain between 1 and 100 characters."
            );
        }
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

    private static String hashRequest(TransferRequest request) {
        String canonical = String.join("\n",
                request.sourceAccountId().toString(),
                request.destinationAccountId().toString(),
                request.amount().stripTrailingZeros().toPlainString(),
                request.transferDate().toString(),
                request.description().trim()
        );
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    private static TransferResponse toResponse(Transfer transfer) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getSourceAccount().getId(),
                transfer.getDestinationAccount().getId(),
                transfer.getAmount(),
                transfer.getCurrency(),
                transfer.getTransferDate(),
                transfer.getDescription(),
                transfer.getCreatedAt(),
                transfer.getArchivedAt()
        );
    }

    public record TransferCreation(TransferResponse transfer, boolean created) {
    }

    record IdempotencyRecord(String requestHash, UUID transferId) {
    }
}
