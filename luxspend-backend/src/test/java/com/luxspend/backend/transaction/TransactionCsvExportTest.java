package com.luxspend.backend.transaction;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountLedgerRepository;
import com.luxspend.backend.account.AccountRepository;
import com.luxspend.backend.account.AccountType;
import com.luxspend.backend.category.Category;
import com.luxspend.backend.category.CategoryRepository;
import com.luxspend.backend.category.CategoryType;
import com.luxspend.backend.subscription.BillRepository;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

class TransactionCsvExportTest {

    @Test
    void exportsEveryPageAndEscapesCsvAndSpreadsheetFormulaFields() throws Exception {
        TransactionRepository transactionRepository = mock(TransactionRepository.class);
        TransactionService service = new TransactionService(
                transactionRepository,
                mock(AccountLedgerRepository.class),
                mock(AccountRepository.class),
                mock(CategoryRepository.class),
                mock(UserRepository.class),
                mock(BillRepository.class)
        );
        AppUser owner = new AppUser("owner@example.test", "Owner", "password-hash");
        Account account = new Account(owner, "Wallet", AccountType.CASH, null, BigDecimal.ZERO);
        Category category = new Category(owner, "Food", CategoryType.EXPENSE, null);
        LocalDate date = LocalDate.of(2026, 12, 1);
        FinancialTransaction first = new FinancialTransaction(
                owner,
                account,
                category,
                TransactionType.EXPENSE,
                new BigDecimal("12.50"),
                "=SUM(1,1)",
                "Local, \"Market\"",
                date,
                PaymentMode.UPI,
                "\n@SUM(1,1)"
        );
        FinancialTransaction second = new FinancialTransaction(
                owner,
                account,
                category,
                TransactionType.EXPENSE,
                new BigDecimal("8.00"),
                "Second page",
                null,
                date.minusDays(1),
                null,
                null
        );
        when(transactionRepository.findAll(
                any(Specification.class),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable pageable = invocation.getArgument(1);
            List<FinancialTransaction> results = pageable.getPageNumber() == 0
                    ? List.of(first)
                    : List.of(second);
            return new PageImpl<>(results, pageable, 501);
        });
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.writeCsv(
                owner.getId(),
                new TransactionFilter(null, null, null, null, null, null, null, null, null),
                Sort.by(Sort.Order.desc("transactionDate")),
                output
        );

        String csv = output.toString(StandardCharsets.UTF_8);
        assertTrue(csv.startsWith(
                "id,type,transaction_date,amount,currency,description,merchant,account_id,category_id,payment_mode,notes,created_at\r\n"
        ));
        assertTrue(csv.contains("\"'=SUM(1,1)\""));
        assertTrue(csv.contains("\"Local, \"\"Market\"\"\""));
        assertTrue(csv.contains("\"'\n@SUM(1,1)\""));
        assertTrue(csv.contains("\"Second page\""));
        verify(transactionRepository, times(2)).findAll(
                any(Specification.class),
                any(Pageable.class)
        );
    }
}
