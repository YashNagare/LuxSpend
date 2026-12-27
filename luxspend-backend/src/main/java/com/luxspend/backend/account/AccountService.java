package com.luxspend.backend.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.luxspend.backend.account.dto.AccountResponse;
import com.luxspend.backend.account.dto.CreateAccountRequest;
import com.luxspend.backend.account.dto.UpdateAccountRequest;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final AccountLedgerRepository accountLedgerRepository;
    private final UserRepository userRepository;

    public AccountService(
            AccountRepository accountRepository,
            AccountLedgerRepository accountLedgerRepository,
            UserRepository userRepository
    ) {
        this.accountRepository = accountRepository;
        this.accountLedgerRepository = accountLedgerRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> list(UUID userId, boolean includeArchived) {
        List<Account> accounts = includeArchived
                ? accountRepository.findAllByUser_IdOrderByNameAsc(userId)
                : accountRepository.findAllByUser_IdAndArchivedAtIsNullOrderByNameAsc(userId);
        Map<UUID, BigDecimal> totals = activityTotals(userId);
        return accounts.stream().map(account -> toResponse(account, totals.get(account.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse get(UUID userId, UUID accountId) {
        return toResponse(findOwnedAccount(userId, accountId), activityTotals(userId).get(accountId));
    }

    @Transactional
    public AccountResponse create(UUID userId, CreateAccountRequest request) {
        validateOpeningBalance(request.type(), request.openingBalance());
        AppUser user = findUser(userId);
        Account account = accountRepository.saveAndFlush(new Account(
                user,
                request.name().trim(),
                request.type(),
                normalizeInstitution(request.institution()),
                request.openingBalance()
        ));
        return toResponse(account, null);
    }

    @Transactional
    public AccountResponse update(UUID userId, UUID accountId, UpdateAccountRequest request) {
        Account account = findOwnedAccount(userId, accountId);
        ensureActive(account.isArchived());
        validateOpeningBalance(request.type(), request.openingBalance());
        if (account.getOpeningBalance().compareTo(request.openingBalance()) != 0
                && accountLedgerRepository.existsByAccount_IdAndUser_Id(accountId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Opening balance cannot be changed after financial activity has been recorded."
            );
        }
        account.update(
                request.name().trim(),
                request.type(),
                normalizeInstitution(request.institution()),
                request.openingBalance()
        );
        return toResponse(account, activityTotals(userId).get(accountId));
    }

    @Transactional
    public void archive(UUID userId, UUID accountId) {
        Account account = findOwnedAccount(userId, accountId);
        account.archive(Instant.now());
    }

    private Account findOwnedAccount(UUID userId, UUID accountId) {
        return accountRepository.findByIdAndUser_Id(accountId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private AppUser findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private Map<UUID, BigDecimal> activityTotals(UUID userId) {
        Map<UUID, BigDecimal> totals = new HashMap<>();
        for (AccountActivityTotals activity : accountLedgerRepository.findAccountActivityTotals(userId)) {
            BigDecimal signedAmount = activity.getDirection() == LedgerDirection.DEBIT
                    ? activity.getAmount().negate()
                    : activity.getAmount();
            totals.merge(activity.getAccountId(), signedAmount, BigDecimal::add);
        }
        return totals;
    }

    private static void validateOpeningBalance(AccountType type, BigDecimal openingBalance) {
        if (type == AccountType.CASH && openingBalance.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cash account opening balances must be nonnegative."
            );
        }
    }

    private static String normalizeInstitution(String institution) {
        return institution == null || institution.isBlank() ? null : institution.trim();
    }

    private static void ensureActive(boolean archived) {
        if (archived) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived accounts cannot be changed.");
        }
    }

    private static AccountResponse toResponse(Account account, BigDecimal activityTotal) {
        BigDecimal balance = account.getOpeningBalance().add(
                activityTotal == null ? BigDecimal.ZERO : activityTotal
        );
        return new AccountResponse(
                account.getId(),
                account.getName(),
                account.getType(),
                account.getInstitution(),
                account.getOpeningBalance(),
                balance,
                account.getCurrency(),
                account.getCreatedAt(),
                account.getArchivedAt()
        );
    }
}
