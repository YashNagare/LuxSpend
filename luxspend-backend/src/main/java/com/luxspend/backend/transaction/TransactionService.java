package com.luxspend.backend.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountLedgerEntry;
import com.luxspend.backend.account.AccountLedgerRepository;
import com.luxspend.backend.account.AccountRepository;
import com.luxspend.backend.account.LedgerDirection;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryRepository;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.subscription.BillRepository;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.transaction.dto.TransactionRequest;
import com.luxspend.backend.transaction.dto.TransactionResponse;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransactionService {

    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "transactionDate", "amount", "description", "createdAt", "type"
    );
    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");

    private final TransactionRepository transactionRepository;
    private final AccountLedgerRepository accountLedgerRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final BillRepository billRepository;

    public TransactionService(
            TransactionRepository transactionRepository,
            AccountLedgerRepository accountLedgerRepository,
            AccountRepository accountRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            BillRepository billRepository
    ) {
        this.transactionRepository = transactionRepository;
        this.accountLedgerRepository = accountLedgerRepository;
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.billRepository = billRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> list(UUID userId, TransactionFilter filter, Pageable pageable) {
        validateFilters(filter);
        validatePageable(pageable);
        Pageable effectivePageable = pageable.getSort().isUnsorted()
                ? org.springframework.data.domain.PageRequest.of(
                        pageable.getPageNumber(),
                        pageable.getPageSize(),
                        Sort.by(Sort.Order.desc("transactionDate"), Sort.Order.desc("createdAt"))
                )
                : pageable;
        Page<FinancialTransaction> page = transactionRepository.findAll(
                TransactionSpecifications.forUser(userId, filter),
                effectivePageable
        );
        return new PageResponse<>(
                page.getContent().stream().map(TransactionService::toResponse).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public TransactionResponse get(UUID userId, UUID transactionId) {
        return toResponse(findOwnedTransaction(userId, transactionId));
    }

    @Transactional
    public TransactionResponse create(UUID userId, TransactionRequest request) {
        validateTransactionDate(request.transactionDate());
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Account account = findActiveAccount(userId, request.accountId());
        Category category = findActiveCategory(userId, request.categoryId(), request.type());
        FinancialTransaction transaction = transactionRepository.saveAndFlush(new FinancialTransaction(
                user,
                account,
                category,
                request.type(),
                request.amount(),
                request.description().trim(),
                normalize(request.merchant()),
                request.transactionDate(),
                request.paymentMode(),
                normalize(request.notes())
        ));
        accountLedgerRepository.save(AccountLedgerEntry.forTransaction(
                user,
                account,
                transaction,
                ledgerDirection(request.type()),
                request.amount(),
                request.transactionDate()
        ));
        return toResponse(transaction);
    }

    @Transactional
    public FinancialTransaction createBillPayment(
            UUID userId,
            UUID accountId,
            UUID categoryId,
            BigDecimal amount,
            String description,
            LocalDate paymentDate,
            PaymentMode paymentMode
    ) {
        validateTransactionDate(paymentDate);
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Account account = findActiveAccount(userId, accountId);
        Category category = findActiveCategory(userId, categoryId, TransactionType.EXPENSE);
        FinancialTransaction transaction = transactionRepository.saveAndFlush(new FinancialTransaction(
                user,
                account,
                category,
                TransactionType.EXPENSE,
                amount,
                description,
                null,
                paymentDate,
                paymentMode,
                null
        ));
        accountLedgerRepository.save(AccountLedgerEntry.forTransaction(
                user,
                account,
                transaction,
                LedgerDirection.DEBIT,
                amount,
                paymentDate
        ));
        return transaction;
    }

    @Transactional
    public TransactionResponse update(UUID userId, UUID transactionId, TransactionRequest request) {
        FinancialTransaction transaction = findOwnedTransaction(userId, transactionId);
        ensureNotBillPayment(userId, transactionId);
        validateTransactionDate(request.transactionDate());
        Account account = findActiveAccount(userId, request.accountId());
        Category category = findActiveCategory(userId, request.categoryId(), request.type());
        AccountLedgerEntry ledgerEntry = findLedgerEntry(userId, transactionId);
        transaction.update(
                account,
                category,
                request.type(),
                request.amount(),
                request.description().trim(),
                normalize(request.merchant()),
                request.transactionDate(),
                request.paymentMode(),
                normalize(request.notes())
        );
        ledgerEntry.update(account, ledgerDirection(request.type()), request.amount(), request.transactionDate());
        return toResponse(transaction);
    }

    @Transactional
    public void archive(UUID userId, UUID transactionId) {
        FinancialTransaction transaction = findOwnedTransaction(userId, transactionId);
        ensureNotBillPayment(userId, transactionId);
        Instant now = Instant.now();
        transaction.archive(now);
        findLedgerEntry(userId, transactionId).archive(now);
    }

    private Account findActiveAccount(UUID userId, UUID accountId) {
        Account account = accountRepository.findByIdAndUser_Id(accountId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        if (account.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived accounts cannot receive transactions.");
        }
        return account;
    }

    private Category findActiveCategory(UUID userId, UUID categoryId, TransactionType type) {
        Category category = categoryRepository.findByIdAndUser_Id(categoryId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        if (category.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived categories cannot be used.");
        }
        CategoryType expectedType = type == TransactionType.INCOME
                ? CategoryType.INCOME
                : CategoryType.EXPENSE;
        if (category.getType() != expectedType) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category type must match transaction type.");
        }
        return category;
    }

    private FinancialTransaction findOwnedTransaction(UUID userId, UUID transactionId) {
        return transactionRepository.findByIdAndUser_IdAndArchivedAtIsNull(transactionId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found."));
    }

    private void ensureNotBillPayment(UUID userId, UUID transactionId) {
        if (billRepository.existsByPaymentTransaction_IdAndUser_Id(transactionId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Bill payment transactions must be managed through their bill occurrence."
            );
        }
    }

    private AccountLedgerEntry findLedgerEntry(UUID userId, UUID transactionId) {
        return accountLedgerRepository.findByTransaction_IdAndUser_Id(transactionId, userId)
                .orElseThrow(() -> new IllegalStateException("Transaction is missing its account ledger entry."));
    }

    private static LedgerDirection ledgerDirection(TransactionType type) {
        return type == TransactionType.INCOME ? LedgerDirection.CREDIT : LedgerDirection.DEBIT;
    }

    private static void validateTransactionDate(LocalDate transactionDate) {
        if (transactionDate.isAfter(LocalDate.now(FINANCIAL_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Transaction date cannot be in the future.");
        }
    }

    private static void validateFilters(TransactionFilter filter) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The start date must not follow the end date.");
        }
        if ((filter.minimumAmount() != null && filter.minimumAmount().signum() < 0)
                || (filter.maximumAmount() != null && filter.maximumAmount().signum() < 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount filters must be nonnegative.");
        }
        if (filter.minimumAmount() != null && filter.maximumAmount() != null
                && filter.minimumAmount().compareTo(filter.maximumAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum amount must not exceed maximum amount.");
        }
        if (filter.query() != null && filter.query().length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query must not exceed 100 characters.");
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

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public static TransactionResponse toResponse(FinancialTransaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getCategory().getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getDescription(),
                transaction.getMerchant(),
                transaction.getTransactionDate(),
                transaction.getPaymentMode(),
                transaction.getNotes(),
                transaction.getCreatedAt()
        );
    }
}
