package com.luxspend.backend.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.luxspend.backend.analytics.dto.AnalyticsBreakdownResponse;
import com.luxspend.backend.analytics.dto.AnalyticsOverviewResponse;
import com.luxspend.backend.analytics.dto.CashFlowResponse;
import com.luxspend.backend.transaction.ExpenseCategoryTotal;
import com.luxspend.backend.transaction.PaymentMode;
import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AnalyticsService {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int MAX_RANGE_DAYS = 366 * 5;
    private static final Set<TransactionType> SUPPORTED_TYPES = Set.of(
            TransactionType.INCOME,
            TransactionType.EXPENSE
    );

    private final TransactionRepository transactionRepository;

    public AnalyticsService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse overview(UUID userId, LocalDate from, LocalDate to) {
        validatePeriod(from, to);
        LocalDate previousTo = from.minusDays(1);
        long spanDays = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate previousFrom = previousTo.minusDays(spanDays - 1);
        BigDecimal income = sum(userId, TransactionType.INCOME, from, to);
        BigDecimal expenses = sum(userId, TransactionType.EXPENSE, from, to);
        BigDecimal previousIncome = sum(userId, TransactionType.INCOME, previousFrom, previousTo);
        BigDecimal previousExpenses = sum(userId, TransactionType.EXPENSE, previousFrom, previousTo);
        return new AnalyticsOverviewResponse(
                from,
                to,
                "INR",
                income,
                expenses,
                income.subtract(expenses),
                previousFrom,
                previousTo,
                previousIncome,
                previousExpenses,
                percentageChange(income, previousIncome),
                percentageChange(expenses, previousExpenses)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<AnalyticsBreakdownResponse.CategoryItem> categories(
            UUID userId,
            LocalDate from,
            LocalDate to,
            TransactionType type,
            Pageable pageable
    ) {
        validatePeriod(from, to);
        validateType(type);
        validatePageable(pageable);
        List<ExpenseCategoryTotal> totals = transactionRepository.findCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                userId,
                type,
                from,
                to,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
        );
        long totalElements = transactionRepository
                .findAllCategoryTotalsByUserAndTypeAndTransactionDateBetween(userId, type, from, to)
                .size();
        int totalPages = (int) Math.ceil((double) totalElements / pageable.getPageSize());
        List<AnalyticsBreakdownResponse.CategoryItem> items = totals.stream()
                .map(total -> new AnalyticsBreakdownResponse.CategoryItem(
                        total.getCategoryId(), total.getCategoryName(), type, total.getAmount()
                ))
                .toList();
        return new PageResponse<>(items, pageable.getPageNumber(), pageable.getPageSize(), totalElements, totalPages);
    }

    @Transactional(readOnly = true)
    public CashFlowResponse cashFlow(UUID userId, LocalDate from, LocalDate to) {
        validatePeriod(from, to);
        if (from.withDayOfMonth(1).plusMonths(60).isBefore(to.withDayOfMonth(1))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cash-flow range must not exceed 60 months.");
        }
        Map<LocalDate, MutableCashFlow> monthly = new HashMap<>();
        transactionRepository.findMonthlyCashFlowTotals(userId, from, to).forEach(total -> {
            MutableCashFlow flow = monthly.computeIfAbsent(total.getMonthStart(), ignored -> new MutableCashFlow());
            if (TransactionType.INCOME.name().equals(total.getType())) {
                flow.income = flow.income.add(total.getAmount());
            } else if (TransactionType.EXPENSE.name().equals(total.getType())) {
                flow.expenses = flow.expenses.add(total.getAmount());
            }
        });
        List<CashFlowResponse.Month> months = new ArrayList<>();
        LocalDate month = from.withDayOfMonth(1);
        LocalDate lastMonth = to.withDayOfMonth(1);
        while (!month.isAfter(lastMonth)) {
            MutableCashFlow flow = monthly.getOrDefault(month, new MutableCashFlow());
            months.add(new CashFlowResponse.Month(
                    month,
                    flow.income,
                    flow.expenses,
                    flow.income.subtract(flow.expenses)
            ));
            month = month.plusMonths(1);
        }
        return new CashFlowResponse(from, to, "INR", months);
    }

    @Transactional(readOnly = true)
    public PageResponse<AnalyticsBreakdownResponse.AccountItem> accounts(
            UUID userId,
            LocalDate from,
            LocalDate to,
            Pageable pageable
    ) {
        validatePeriod(from, to);
        validatePageable(pageable);
        List<AnalyticsBreakdownResponse.AccountItem> all = transactionRepository.findAccountTotals(userId, from, to)
                .stream()
                .map(total -> new AnalyticsBreakdownResponse.AccountItem(
                        total.getAccountId(), total.getAccountName(), total.getType(), total.getAmount()
                ))
                .toList();
        return page(all, pageable);
    }

    @Transactional(readOnly = true)
    public PageResponse<AnalyticsBreakdownResponse.PaymentModeItem> paymentModes(
            UUID userId,
            LocalDate from,
            LocalDate to,
            Pageable pageable
    ) {
        validatePeriod(from, to);
        validatePageable(pageable);
        List<AnalyticsBreakdownResponse.PaymentModeItem> all =
                transactionRepository.findPaymentModeTotals(userId, from, to).stream()
                        .map(total -> new AnalyticsBreakdownResponse.PaymentModeItem(
                                total.getPaymentMode().name(), total.getType(), total.getAmount()
                        ))
                        .toList();
        return page(all, pageable);
    }

    @Transactional(readOnly = true)
    public PageResponse<AnalyticsBreakdownResponse.MerchantItem> merchants(
            UUID userId,
            LocalDate from,
            LocalDate to,
            Pageable pageable
    ) {
        validatePeriod(from, to);
        validatePageable(pageable);
        var page = transactionRepository.findMerchantTotals(
                userId,
                from,
                to,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
        );
        List<AnalyticsBreakdownResponse.MerchantItem> items = page.getContent().stream()
                .map(total -> new AnalyticsBreakdownResponse.MerchantItem(
                        total.getMerchant(), total.getAmount(), total.getTransactionCount()
                ))
                .toList();
        return new PageResponse<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    private BigDecimal sum(UUID userId, TransactionType type, LocalDate from, LocalDate to) {
        return transactionRepository.sumByUserAndTypeAndTransactionDateBetween(userId, type, from, to);
    }

    private static BigDecimal percentageChange(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(ONE_HUNDRED).divide(previous, 2, RoundingMode.HALF_UP);
    }

    private static void validatePeriod(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid from/to date range is required.");
        }
        if (to.isAfter(LocalDate.now(FINANCIAL_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Analytics end date cannot be in the future.");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1 > MAX_RANGE_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Analytics range must not exceed five years.");
        }
    }

    private static void validateType(TransactionType type) {
        if (type == null || !SUPPORTED_TYPES.contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Analytics type must be INCOME or EXPENSE.");
        }
    }

    private static void validatePageable(Pageable pageable) {
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1 || pageable.getPageSize() > 100
                || pageable.getSort().isSorted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must be 1-100 and sorting is fixed.");
        }
    }

    private static <T> PageResponse<T> page(List<T> all, Pageable pageable) {
        long requestedFrom = (long) pageable.getPageNumber() * pageable.getPageSize();
        int fromIndex = (int) Math.min(requestedFrom, all.size());
        int toIndex = Math.min(fromIndex + pageable.getPageSize(), all.size());
        int totalPages = (int) Math.ceil((double) all.size() / pageable.getPageSize());
        return new PageResponse<>(
                all.subList(fromIndex, toIndex),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                all.size(),
                totalPages
        );
    }

    private static final class MutableCashFlow {
        private BigDecimal income = BigDecimal.ZERO;
        private BigDecimal expenses = BigDecimal.ZERO;
    }
}
