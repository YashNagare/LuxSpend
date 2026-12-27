package com.luxspend.backend.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.luxspend.backend.account.AccountService;
import com.luxspend.backend.account.dto.AccountResponse;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse.CategorySpending;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse.ExpenseComparison;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse.MonthlyExpenseTrendPoint;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse.Period;
import com.luxspend.backend.dashboard.dto.DashboardSummaryResponse.RecentActivity;
import com.luxspend.backend.goal.GoalService;
import com.luxspend.backend.goal.dto.GoalResponse;
import com.luxspend.backend.investment.InvestmentService;
import com.luxspend.backend.subscription.SubscriptionService;
import com.luxspend.backend.transaction.ExpenseCategoryTotal;
import com.luxspend.backend.transaction.FinancialTransaction;
import com.luxspend.backend.transaction.TransactionRepository;
import com.luxspend.backend.transaction.TransactionType;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.transfer.Transfer;
import com.luxspend.backend.transfer.TransferRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal PERCENTAGE_MULTIPLIER = new BigDecimal("100");
    private static final int TOP_CATEGORY_LIMIT = 5;
    private static final int RECENT_ACTIVITY_LIMIT = 5;

    private final AccountService accountService;
    private final TransactionRepository transactionRepository;
    private final TransferRepository transferRepository;
    private final InvestmentService investmentService;
    private final GoalService goalService;
    private final SubscriptionService subscriptionService;

    public DashboardService(
            AccountService accountService,
            TransactionRepository transactionRepository,
            TransferRepository transferRepository,
            InvestmentService investmentService,
            GoalService goalService,
            SubscriptionService subscriptionService
    ) {
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
        this.transferRepository = transferRepository;
        this.investmentService = investmentService;
        this.goalService = goalService;
        this.subscriptionService = subscriptionService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary(UUID userId) {
        LocalDate today = LocalDate.now(FINANCIAL_ZONE);
        LocalDate currentFrom = today.withDayOfMonth(1);
        LocalDate previousTo = today.minusMonths(1);
        LocalDate previousFrom = previousTo.withDayOfMonth(1);
        Period currentPeriod = new Period(currentFrom, today);
        Period previousPeriod = new Period(previousFrom, previousTo);

        List<AccountResponse> accountBalances = accountService.list(userId, false);
        BigDecimal totalBalance = accountBalances.stream()
                .map(AccountResponse::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal currentExpenses = transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, currentFrom, today
        );
        BigDecimal previousExpenses = transactionRepository.sumByUserAndTypeAndTransactionDateBetween(
                userId, TransactionType.EXPENSE, previousFrom, previousTo
        );
        ExpenseComparison comparison = new ExpenseComparison(
                currentPeriod,
                previousPeriod,
                currentExpenses,
                previousExpenses,
                percentageChange(currentExpenses, previousExpenses)
        );

        List<CategorySpending> topCategories = transactionRepository
                .findCategoryTotalsByUserAndTypeAndTransactionDateBetween(
                        userId,
                        TransactionType.EXPENSE,
                        currentFrom,
                        today,
                        PageRequest.of(0, TOP_CATEGORY_LIMIT)
                )
                .stream()
                .map(total -> toCategorySpending(total, currentExpenses))
                .toList();

        List<MonthlyExpenseTrendPoint> monthlyExpenseTrend = monthlyExpenseTrend(userId, today);
        PageResponse<GoalResponse> goalPage = goalService.list(
                userId,
                false,
                PageRequest.of(0, 5, Sort.by(Sort.Order.asc("targetDate"), Sort.Order.asc("name")))
        );
        List<RecentActivity> recentActivities = recentActivities(userId);
        return new DashboardSummaryResponse(
                currentPeriod,
                "INR",
                totalBalance,
                accountBalances,
                comparison,
                monthlyExpenseTrend,
                topCategories,
                recentActivities,
                investmentService.summary(userId),
                goalPage.items(),
                subscriptionService.dashboardSummary(userId)
        );
    }

    private List<MonthlyExpenseTrendPoint> monthlyExpenseTrend(UUID userId, LocalDate today) {
        LocalDate firstMonth = today.minusMonths(5).withDayOfMonth(1);
        Map<LocalDate, BigDecimal> amountsByMonth = transactionRepository
                .findMonthlyExpenseTotals(userId, firstMonth, today)
                .stream()
                .collect(Collectors.toMap(
                        TransactionRepository.MonthlyExpenseTotal::getMonthStart,
                        TransactionRepository.MonthlyExpenseTotal::getAmount,
                        BigDecimal::add
                ));
        return Stream.iterate(firstMonth, month -> month.plusMonths(1))
                .limit(6)
                .map(month -> new MonthlyExpenseTrendPoint(month, amountsByMonth.getOrDefault(month, BigDecimal.ZERO)))
                .toList();
    }

    private List<RecentActivity> recentActivities(UUID userId) {
        List<RecentActivity> transactionActivities = transactionRepository
                .findTop5ByUser_IdAndArchivedAtIsNullOrderByTransactionDateDescCreatedAtDesc(userId)
                .stream()
                .map(DashboardService::toRecentActivity)
                .toList();
        List<RecentActivity> transferActivities = transferRepository
                .findTop5ByUser_IdAndArchivedAtIsNullOrderByTransferDateDescCreatedAtDesc(userId)
                .stream()
                .map(DashboardService::toRecentActivity)
                .toList();
        return Stream.concat(transactionActivities.stream(), transferActivities.stream())
                .sorted(Comparator.comparing(RecentActivity::date, Comparator.reverseOrder())
                        .thenComparing(RecentActivity::createdAt, Comparator.reverseOrder())
                        .thenComparing(RecentActivity::id))
                .limit(RECENT_ACTIVITY_LIMIT)
                .toList();
    }

    private static CategorySpending toCategorySpending(ExpenseCategoryTotal total, BigDecimal totalExpenses) {
        BigDecimal percentage = totalExpenses.signum() == 0
                ? BigDecimal.ZERO
                : total.getAmount().multiply(PERCENTAGE_MULTIPLIER).divide(totalExpenses, 2, RoundingMode.HALF_UP);
        return new CategorySpending(
                total.getCategoryId(),
                total.getCategoryName(),
                total.getAmount(),
                percentage
        );
    }

    private static BigDecimal percentageChange(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous)
                .multiply(PERCENTAGE_MULTIPLIER)
                .divide(previous, 2, RoundingMode.HALF_UP);
    }

    private static RecentActivity toRecentActivity(FinancialTransaction transaction) {
        return new RecentActivity(
                transaction.getId(),
                DashboardActivityType.valueOf(transaction.getType().name()),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getDescription(),
                transaction.getMerchant(),
                transaction.getTransactionDate(),
                transaction.getAccount().getId(),
                transaction.getCategory().getId(),
                transaction.getCategory().getName(),
                transaction.getPaymentMode(),
                null,
                null,
                transaction.getCreatedAt()
        );
    }

    private static RecentActivity toRecentActivity(Transfer transfer) {
        return new RecentActivity(
                transfer.getId(),
                DashboardActivityType.TRANSFER,
                transfer.getAmount(),
                transfer.getCurrency(),
                transfer.getDescription(),
                null,
                transfer.getTransferDate(),
                null,
                null,
                null,
                null,
                transfer.getSourceAccount().getId(),
                transfer.getDestinationAccount().getId(),
                transfer.getCreatedAt()
        );
    }
}
