package com.luxspend.backend.investment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.investment.dto.CreateInvestmentRequest;
import com.luxspend.backend.investment.dto.CreateInvestmentValuationRequest;
import com.luxspend.backend.investment.dto.UpdateInvestmentRequest;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class InvestmentServiceTest {

    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("Asia/Kolkata");

    @Test
    void createStoresInitialValuationAndCalculatesReturn() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        UUID userId = UUID.randomUUID();
        AppUser owner = owner();
        LocalDate date = LocalDate.now(FINANCIAL_ZONE);
        CreateInvestmentRequest request = new CreateInvestmentRequest(
                InvestmentAssetType.MUTUAL_FUND,
                "  Index Fund  ",
                date.minusYears(1),
                new BigDecimal("1000.00"),
                new BigDecimal("10.500000"),
                new BigDecimal("1250.00"),
                date
        );
        when(userRepository.findById(userId)).thenReturn(Optional.of(owner));
        when(investmentRepository.saveAndFlush(any(Investment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(valuationRepository.saveAndFlush(any(InvestmentValuation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(userId, request);

        assertEquals("Index Fund", response.name());
        assertEquals(new BigDecimal("1000.00"), response.investedAmount());
        assertEquals(new BigDecimal("1250.00"), response.currentValue());
        assertEquals(new BigDecimal("250.00"), response.profitLoss());
        assertEquals(new BigDecimal("25.00"), response.roiPercent());
        assertEquals(date, response.valuationDate());
        verify(valuationRepository).saveAndFlush(any(InvestmentValuation.class));
    }

    @Test
    void sameDateValuationReplacesExistingSnapshotAndKeepsSnapshotCostBasis() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        UUID userId = UUID.randomUUID();
        AppUser owner = owner();
        LocalDate date = LocalDate.now(FINANCIAL_ZONE);
        Investment investment = investment(owner, date.minusMonths(1), new BigDecimal("900.00"));
        InvestmentValuation valuation = new InvestmentValuation(
                investment,
                owner,
                date,
                new BigDecimal("800.00"),
                new BigDecimal("950.00")
        );
        when(investmentRepository.findActiveByIdAndUserIdForUpdate(investment.getId(), userId))
                .thenReturn(Optional.of(investment));
        when(valuationRepository.findByInvestment_IdAndValuationDate(investment.getId(), date))
                .thenReturn(Optional.of(valuation));
        when(valuationRepository.saveAndFlush(valuation)).thenReturn(valuation);

        var result = service.addValuation(
                userId,
                investment.getId(),
                new CreateInvestmentValuationRequest(date, new BigDecimal("1000.00"), new BigDecimal("850.00"))
        );

        assertFalse(result.created());
        assertEquals(new BigDecimal("850.00"), result.valuation().investedAmount());
        assertEquals(new BigDecimal("1000.00"), result.valuation().currentValue());
        assertEquals(new BigDecimal("150.00"), result.valuation().profitLoss());
        assertEquals(new BigDecimal("17.65"), result.valuation().roiPercent());
    }

    @Test
    void updatingCostBasisChangesCurrentReturnWithoutRewritingHistory() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        UUID userId = UUID.randomUUID();
        AppUser owner = owner();
        LocalDate purchaseDate = LocalDate.now(FINANCIAL_ZONE).minusMonths(2);
        LocalDate valuationDate = purchaseDate.plusMonths(1);
        Investment investment = investment(owner, purchaseDate, new BigDecimal("100.00"));
        InvestmentValuation latestValuation = new InvestmentValuation(
                investment, owner, valuationDate, new BigDecimal("100.00"), new BigDecimal("150.00")
        );
        when(investmentRepository.findActiveByIdAndUserIdForUpdate(investment.getId(), userId))
                .thenReturn(Optional.of(investment));
        when(valuationRepository.existsByInvestment_IdAndValuationDateBefore(investment.getId(), purchaseDate))
                .thenReturn(false);
        when(investmentRepository.saveAndFlush(investment)).thenReturn(investment);
        when(valuationRepository.findLatestForInvestments(List.of(investment.getId())))
                .thenReturn(List.of(latestValuation));

        var response = service.update(
                userId,
                investment.getId(),
                new UpdateInvestmentRequest(
                        InvestmentAssetType.STOCK,
                        "Example share",
                        purchaseDate,
                        new BigDecimal("125.00"),
                        null
                )
        );

        assertEquals(new BigDecimal("125.00"), response.investedAmount());
        assertEquals(new BigDecimal("150.00"), response.currentValue());
        assertEquals(new BigDecimal("25.00"), response.profitLoss());
        assertEquals(new BigDecimal("20.00"), response.roiPercent());
        assertEquals(new BigDecimal("100.00"), latestValuation.getInvestedAmount());
    }

    @Test
    void summaryAggregatesActivePositionsByAssetType() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        UUID userId = UUID.randomUUID();
        InvestmentRepository.InvestmentPortfolioRow gain = portfolioRow(
                "STOCK", "100.00", "125.00"
        );
        InvestmentRepository.InvestmentPortfolioRow loss = portfolioRow(
                "STOCK", "50.00", "40.00"
        );
        InvestmentRepository.InvestmentPortfolioRow gold = portfolioRow(
                "GOLD", "50.00", "60.00"
        );
        when(investmentRepository.findActivePortfolioRows(userId)).thenReturn(List.of(gain, loss, gold));

        var response = service.summary(userId);

        assertEquals(3, response.positionCount());
        assertEquals(new BigDecimal("200.00"), response.investedAmount());
        assertEquals(new BigDecimal("225.00"), response.currentValue());
        assertEquals(new BigDecimal("25.00"), response.profitLoss());
        assertEquals(new BigDecimal("12.50"), response.roiPercent());
        assertEquals(2, response.byAssetType().size());
        var stock = response.byAssetType().stream()
                .filter(row -> row.assetType() == InvestmentAssetType.STOCK)
                .findFirst()
                .orElseThrow();
        assertEquals(2, stock.positionCount());
        assertEquals(new BigDecimal("150.00"), stock.investedAmount());
        assertEquals(new BigDecimal("165.00"), stock.currentValue());
        assertEquals(new BigDecimal("15.00"), stock.profitLoss());
    }

    @Test
    void zeroValuationAndEmptyPortfolioHaveDefinedRoi() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        UUID userId = UUID.randomUUID();
        InvestmentRepository.InvestmentPortfolioRow zeroValuePosition =
                portfolioRow("OTHER", "100.00", "0.00");
        when(investmentRepository.findActivePortfolioRows(userId))
                .thenReturn(List.of(zeroValuePosition));

        var zeroValueSummary = service.summary(userId);

        assertEquals(new BigDecimal("-100.00"), zeroValueSummary.roiPercent());
        when(investmentRepository.findActivePortfolioRows(userId)).thenReturn(List.of());

        var emptySummary = service.summary(userId);

        assertEquals(BigDecimal.ZERO, emptySummary.investedAmount());
        assertEquals(BigDecimal.ZERO, emptySummary.currentValue());
        assertEquals(BigDecimal.ZERO, emptySummary.profitLoss());
        assertNull(emptySummary.roiPercent());
        assertTrue(emptySummary.byAssetType().isEmpty());
    }

    @Test
    void futurePurchaseDateIsRejectedBeforePersistence() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        LocalDate tomorrow = LocalDate.now(FINANCIAL_ZONE).plusDays(1);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        UUID.randomUUID(),
                        new CreateInvestmentRequest(
                                InvestmentAssetType.STOCK,
                                "Share",
                                tomorrow,
                                BigDecimal.ONE,
                                null,
                                BigDecimal.ONE,
                                tomorrow
                        )
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(investmentRepository, valuationRepository, userRepository);
    }

    @Test
    void valuationBeforePurchaseDateIsRejected() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        UUID userId = UUID.randomUUID();
        AppUser owner = owner();
        LocalDate purchaseDate = LocalDate.now(FINANCIAL_ZONE).minusMonths(1);
        Investment investment = investment(owner, purchaseDate, new BigDecimal("100.00"));
        when(investmentRepository.findActiveByIdAndUserIdForUpdate(investment.getId(), userId))
                .thenReturn(Optional.of(investment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.addValuation(
                        userId,
                        investment.getId(),
                        new CreateInvestmentValuationRequest(
                                purchaseDate.minusDays(1),
                                new BigDecimal("120.00"),
                                null
                        )
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(valuationRepository, never()).saveAndFlush(any(InvestmentValuation.class));
    }

    @Test
    void archivedOrForeignInvestmentsCannotBeUpdated() {
        InvestmentRepository investmentRepository = mock(InvestmentRepository.class);
        InvestmentValuationRepository valuationRepository = mock(InvestmentValuationRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        InvestmentService service = new InvestmentService(investmentRepository, valuationRepository, userRepository);
        UUID userId = UUID.randomUUID();
        UUID investmentId = UUID.randomUUID();
        when(investmentRepository.findActiveByIdAndUserIdForUpdate(investmentId, userId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.update(
                        userId,
                        investmentId,
                        new UpdateInvestmentRequest(
                                InvestmentAssetType.OTHER,
                                "Other",
                                LocalDate.now(FINANCIAL_ZONE),
                                new BigDecimal("1.00"),
                                null
                        )
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(investmentRepository, never()).saveAndFlush(any(Investment.class));
    }

    private static AppUser owner() {
        return new AppUser("owner@example.test", "Owner", "password-hash");
    }

    private static Investment investment(AppUser user, LocalDate purchaseDate, BigDecimal investedAmount) {
        return new Investment(user, InvestmentAssetType.STOCK, "Example share", purchaseDate, investedAmount, null);
    }

    private static InvestmentRepository.InvestmentPortfolioRow portfolioRow(
            String assetType,
            String investedAmount,
            String currentValue
    ) {
        InvestmentRepository.InvestmentPortfolioRow row = mock(InvestmentRepository.InvestmentPortfolioRow.class);
        when(row.getAssetType()).thenReturn(assetType);
        when(row.getInvestedAmount()).thenReturn(new BigDecimal(investedAmount));
        when(row.getCurrentValue()).thenReturn(new BigDecimal(currentValue));
        return row;
    }
}
