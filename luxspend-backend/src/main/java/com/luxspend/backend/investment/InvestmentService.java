package com.luxspend.backend.investment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.luxspend.backend.investment.dto.CreateInvestmentRequest;
import com.luxspend.backend.investment.dto.CreateInvestmentValuationRequest;
import com.luxspend.backend.investment.dto.InvestmentResponse;
import com.luxspend.backend.investment.dto.InvestmentSummaryResponse;
import com.luxspend.backend.investment.dto.InvestmentTypeBreakdown;
import com.luxspend.backend.investment.dto.InvestmentValuationResponse;
import com.luxspend.backend.investment.dto.UpdateInvestmentRequest;
import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InvestmentService {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal PERCENTAGE_MULTIPLIER = new BigDecimal("100");
    private static final Set<String> INVESTMENT_SORT_FIELDS = Set.of(
            "name", "assetType", "purchaseDate", "investedAmount", "createdAt"
    );
    private static final Set<String> VALUATION_SORT_FIELDS = Set.of(
            "valuationDate", "investedAmount", "currentValue", "createdAt"
    );

    private final InvestmentRepository investmentRepository;
    private final InvestmentValuationRepository valuationRepository;
    private final UserRepository userRepository;

    public InvestmentService(
            InvestmentRepository investmentRepository,
            InvestmentValuationRepository valuationRepository,
            UserRepository userRepository
    ) {
        this.investmentRepository = investmentRepository;
        this.valuationRepository = valuationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<InvestmentResponse> list(UUID userId, boolean includeArchived, Pageable pageable) {
        validatePageable(pageable, INVESTMENT_SORT_FIELDS);
        var investments = includeArchived
                ? investmentRepository.findAllByUser_Id(userId, pageable)
                : investmentRepository.findAllByUser_IdAndArchivedAtIsNull(userId, pageable);
        Map<UUID, InvestmentValuation> latestValuations = latestValuations(investments.getContent());
        return new PageResponse<>(
                investments.getContent().stream()
                        .map(investment -> toInvestmentResponse(investment, latestValuations.get(investment.getId())))
                        .toList(),
                investments.getNumber(),
                investments.getSize(),
                investments.getTotalElements(),
                investments.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public InvestmentResponse get(UUID userId, UUID investmentId) {
        Investment investment = findOwnedInvestment(userId, investmentId);
        return toInvestmentResponse(investment, latestValuation(investment));
    }

    @Transactional
    public InvestmentResponse create(UUID userId, CreateInvestmentRequest request) {
        validatePurchaseDate(request.purchaseDate());
        validateValuationDate(request.valuationDate());
        validateValuationNotBeforePurchase(request.valuationDate(), request.purchaseDate());
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        Investment investment = investmentRepository.saveAndFlush(new Investment(
                user,
                request.assetType(),
                request.name().trim(),
                request.purchaseDate(),
                request.investedAmount(),
                request.units()
        ));
        InvestmentValuation valuation = valuationRepository.saveAndFlush(new InvestmentValuation(
                investment,
                user,
                request.valuationDate(),
                request.investedAmount(),
                request.currentValue()
        ));
        return toInvestmentResponse(investment, valuation);
    }

    @Transactional
    public InvestmentResponse update(UUID userId, UUID investmentId, UpdateInvestmentRequest request) {
        validatePurchaseDate(request.purchaseDate());
        Investment investment = findActiveForUpdate(userId, investmentId);
        if (valuationRepository.existsByInvestment_IdAndValuationDateBefore(investmentId, request.purchaseDate())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Purchase date cannot be after an existing valuation date."
            );
        }
        investment.update(
                request.assetType(),
                request.name().trim(),
                request.purchaseDate(),
                request.investedAmount(),
                request.units()
        );
        investmentRepository.saveAndFlush(investment);
        return toInvestmentResponse(investment, latestValuation(investment));
    }

    @Transactional
    public void archive(UUID userId, UUID investmentId) {
        findActiveForUpdate(userId, investmentId).archive(Instant.now());
    }

    @Transactional(readOnly = true)
    public InvestmentSummaryResponse summary(UUID userId) {
        List<InvestmentRepository.InvestmentPortfolioRow> rows =
                investmentRepository.findActivePortfolioRows(userId);
        EnumMap<InvestmentAssetType, TypeTotals> byAssetType = new EnumMap<>(InvestmentAssetType.class);
        BigDecimal investedAmount = BigDecimal.ZERO;
        BigDecimal currentValue = BigDecimal.ZERO;
        for (InvestmentRepository.InvestmentPortfolioRow row : rows) {
            InvestmentAssetType assetType = InvestmentAssetType.valueOf(row.getAssetType());
            BigDecimal rowInvested = requireValue(row.getInvestedAmount(), "invested amount");
            BigDecimal rowValue = requireValue(row.getCurrentValue(), "latest current value");
            byAssetType.computeIfAbsent(assetType, ignored -> new TypeTotals()).add(rowInvested, rowValue);
            investedAmount = investedAmount.add(rowInvested);
            currentValue = currentValue.add(rowValue);
        }
        BigDecimal profitLoss = currentValue.subtract(investedAmount);
        List<InvestmentTypeBreakdown> breakdown = byAssetType.entrySet().stream()
                .map(entry -> toTypeBreakdown(entry.getKey(), entry.getValue()))
                .toList();
        return new InvestmentSummaryResponse(
                "INR",
                rows.size(),
                investedAmount,
                currentValue,
                profitLoss,
                roiPercent(investedAmount, profitLoss),
                breakdown
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<InvestmentValuationResponse> valuations(
            UUID userId,
            UUID investmentId,
            Pageable pageable
    ) {
        findOwnedInvestment(userId, investmentId);
        validatePageable(pageable, VALUATION_SORT_FIELDS);
        var valuations = valuationRepository.findAllByInvestment_IdAndUser_Id(investmentId, userId, pageable);
        return new PageResponse<>(
                valuations.getContent().stream().map(InvestmentService::toValuationResponse).toList(),
                valuations.getNumber(),
                valuations.getSize(),
                valuations.getTotalElements(),
                valuations.getTotalPages()
        );
    }

    @Transactional
    public ValuationResult addValuation(
            UUID userId,
            UUID investmentId,
            CreateInvestmentValuationRequest request
    ) {
        validateValuationDate(request.valuationDate());
        Investment investment = findActiveForUpdate(userId, investmentId);
        validateValuationNotBeforePurchase(request.valuationDate(), investment.getPurchaseDate());
        BigDecimal investedAmount = request.investedAmount() == null
                ? investment.getInvestedAmount()
                : request.investedAmount();
        InvestmentValuation valuation = valuationRepository
                .findByInvestment_IdAndValuationDate(investmentId, request.valuationDate())
                .orElse(null);
        boolean created = valuation == null;
        if (created) {
            valuation = new InvestmentValuation(
                    investment,
                    investment.getUser(),
                    request.valuationDate(),
                    investedAmount,
                    request.currentValue()
            );
        } else {
            valuation.update(investedAmount, request.currentValue());
        }
        InvestmentValuation saved = valuationRepository.saveAndFlush(valuation);
        return new ValuationResult(toValuationResponse(saved), created);
    }

    private Investment findOwnedInvestment(UUID userId, UUID investmentId) {
        return investmentRepository.findByIdAndUser_Id(investmentId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investment not found."));
    }

    private Investment findActiveForUpdate(UUID userId, UUID investmentId) {
        return investmentRepository.findActiveByIdAndUserIdForUpdate(investmentId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investment not found."));
    }

    private Map<UUID, InvestmentValuation> latestValuations(List<Investment> investments) {
        if (investments.isEmpty()) {
            return Map.of();
        }
        List<UUID> investmentIds = investments.stream().map(Investment::getId).toList();
        return valuationRepository.findLatestForInvestments(investmentIds).stream()
                .collect(Collectors.toMap(valuation -> valuation.getInvestment().getId(), Function.identity()));
    }

    private InvestmentValuation latestValuation(Investment investment) {
        return latestValuations(List.of(investment)).get(investment.getId());
    }

    private static InvestmentResponse toInvestmentResponse(
            Investment investment,
            InvestmentValuation valuation
    ) {
        if (valuation == null) {
            throw new IllegalStateException("Investment is missing its initial valuation.");
        }
        BigDecimal profitLoss = valuation.getCurrentValue().subtract(investment.getInvestedAmount());
        return new InvestmentResponse(
                investment.getId(),
                investment.getAssetType(),
                investment.getName(),
                investment.getPurchaseDate(),
                investment.getInvestedAmount(),
                investment.getUnits(),
                valuation.getCurrentValue(),
                valuation.getValuationDate(),
                profitLoss,
                roiPercent(investment.getInvestedAmount(), profitLoss),
                investment.getCurrency(),
                investment.getCreatedAt(),
                investment.getUpdatedAt(),
                investment.getArchivedAt()
        );
    }

    private static InvestmentValuationResponse toValuationResponse(InvestmentValuation valuation) {
        BigDecimal profitLoss = valuation.getCurrentValue().subtract(valuation.getInvestedAmount());
        return new InvestmentValuationResponse(
                valuation.getId(),
                valuation.getValuationDate(),
                valuation.getInvestedAmount(),
                valuation.getCurrentValue(),
                profitLoss,
                roiPercent(valuation.getInvestedAmount(), profitLoss),
                valuation.getCreatedAt(),
                valuation.getUpdatedAt()
        );
    }

    private static InvestmentTypeBreakdown toTypeBreakdown(InvestmentAssetType assetType, TypeTotals totals) {
        BigDecimal profitLoss = totals.currentValue.subtract(totals.investedAmount);
        return new InvestmentTypeBreakdown(
                assetType,
                totals.positionCount,
                totals.investedAmount,
                totals.currentValue,
                profitLoss,
                roiPercent(totals.investedAmount, profitLoss)
        );
    }

    private static BigDecimal roiPercent(BigDecimal investedAmount, BigDecimal profitLoss) {
        if (investedAmount.signum() == 0) {
            return null;
        }
        return profitLoss.multiply(PERCENTAGE_MULTIPLIER)
                .divide(investedAmount, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal requireValue(BigDecimal value, String field) {
        if (value == null) {
            throw new IllegalStateException("Investment portfolio row is missing its " + field + ".");
        }
        return value;
    }

    private static void validatePurchaseDate(LocalDate purchaseDate) {
        if (purchaseDate.isAfter(LocalDate.now(FINANCIAL_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Purchase date cannot be in the future.");
        }
    }

    private static void validateValuationDate(LocalDate valuationDate) {
        if (valuationDate.isAfter(LocalDate.now(FINANCIAL_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valuation date cannot be in the future.");
        }
    }

    private static void validateValuationNotBeforePurchase(LocalDate valuationDate, LocalDate purchaseDate) {
        if (valuationDate.isBefore(purchaseDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valuation date cannot be before the purchase date."
            );
        }
    }

    private static void validatePageable(Pageable pageable, Set<String> sortableFields) {
        if (pageable.getPageSize() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must not exceed 100.");
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!sortableFields.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field.");
            }
        }
    }

    private static final class TypeTotals {
        private long positionCount;
        private BigDecimal investedAmount = BigDecimal.ZERO;
        private BigDecimal currentValue = BigDecimal.ZERO;

        private void add(BigDecimal invested, BigDecimal value) {
            positionCount++;
            investedAmount = investedAmount.add(invested);
            currentValue = currentValue.add(value);
        }
    }

    public record ValuationResult(InvestmentValuationResponse valuation, boolean created) {
    }
}
