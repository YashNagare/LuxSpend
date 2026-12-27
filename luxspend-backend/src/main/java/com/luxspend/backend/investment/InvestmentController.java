package com.luxspend.backend.investment;

import java.net.URI;
import java.util.UUID;

import com.luxspend.backend.investment.dto.CreateInvestmentRequest;
import com.luxspend.backend.investment.dto.CreateInvestmentValuationRequest;
import com.luxspend.backend.investment.dto.InvestmentResponse;
import com.luxspend.backend.investment.dto.InvestmentSummaryResponse;
import com.luxspend.backend.investment.dto.InvestmentValuationResponse;
import com.luxspend.backend.investment.dto.UpdateInvestmentRequest;
import com.luxspend.backend.transaction.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/investments")
public class InvestmentController {

    private final InvestmentService investmentService;

    public InvestmentController(InvestmentService investmentService) {
        this.investmentService = investmentService;
    }

    @GetMapping
    public PageResponse<InvestmentResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean includeArchived,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name,asc") String sort
    ) {
        return investmentService.list(userId(jwt), includeArchived, pageable(page, size, sort));
    }

    @GetMapping("/summary")
    public InvestmentSummaryResponse summary(@AuthenticationPrincipal Jwt jwt) {
        return investmentService.summary(userId(jwt));
    }

    @GetMapping("/{investmentId}")
    public InvestmentResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID investmentId
    ) {
        return investmentService.get(userId(jwt), investmentId);
    }

    @PostMapping
    public ResponseEntity<InvestmentResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateInvestmentRequest request
    ) {
        InvestmentResponse investment = investmentService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/investments/" + investment.id())).body(investment);
    }

    @PutMapping("/{investmentId}")
    public InvestmentResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID investmentId,
            @Valid @RequestBody UpdateInvestmentRequest request
    ) {
        return investmentService.update(userId(jwt), investmentId, request);
    }

    @DeleteMapping("/{investmentId}")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID investmentId
    ) {
        investmentService.archive(userId(jwt), investmentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{investmentId}/valuations")
    public PageResponse<InvestmentValuationResponse> valuations(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID investmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "valuationDate,desc") String sort
    ) {
        return investmentService.valuations(userId(jwt), investmentId, pageable(page, size, sort));
    }

    @PostMapping("/{investmentId}/valuations")
    public ResponseEntity<InvestmentValuationResponse> addValuation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID investmentId,
            @Valid @RequestBody CreateInvestmentValuationRequest request
    ) {
        InvestmentService.ValuationResult result = investmentService.addValuation(
                userId(jwt),
                investmentId,
                request
        );
        URI location = URI.create("/api/v1/investments/" + investmentId + "/valuations");
        return result.created()
                ? ResponseEntity.created(location).body(result.valuation())
                : ResponseEntity.ok(result.valuation());
    }

    private static Pageable pageable(int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be nonnegative and size must be 1-100."
            );
        }
        return PageRequest.of(page, size, parseSort(sort));
    }

    private static Sort parseSort(String sort) {
        String[] parts = sort.split(",", -1);
        if (parts.length > 2 || parts[0].isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort must be a field and optional direction.");
        }
        Sort.Direction direction;
        if (parts.length == 1 || parts[1].equalsIgnoreCase("asc")) {
            direction = Sort.Direction.ASC;
        } else if (parts[1].equalsIgnoreCase("desc")) {
            direction = Sort.Direction.DESC;
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort direction must be asc or desc.");
        }
        return Sort.by(direction, parts[0]);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
