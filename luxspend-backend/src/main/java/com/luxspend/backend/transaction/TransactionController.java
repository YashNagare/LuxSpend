package com.luxspend.backend.transaction;

import java.net.URI;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.transaction.dto.TransactionRequest;
import com.luxspend.backend.transaction.dto.TransactionResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping
    public PageResponse<TransactionResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) PaymentMode paymentMode,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "transactionDate,desc") String sort
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be nonnegative and size must be 1-100."
            );
        }
        Pageable pageable = PageRequest.of(page, size, parseSort(sort));
        TransactionFilter filter = toFilter(
                type,
                from,
                to,
                categoryId,
                accountId,
                paymentMode,
                q,
                minAmount,
                maxAmount
        );
        return transactionService.list(userId(jwt), filter, pageable);
    }

    @GetMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<StreamingResponseBody> exportCsv(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) PaymentMode paymentMode,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(defaultValue = "transactionDate,desc") String sort
    ) {
        TransactionFilter filter = toFilter(
                type,
                from,
                to,
                categoryId,
                accountId,
                paymentMode,
                q,
                minAmount,
                maxAmount
        );
        Sort requestedSort = parseSort(sort);
        transactionService.validateCsvExport(filter, requestedSort);
        UUID userId = userId(jwt);
        StreamingResponseBody body = output -> transactionService.writeCsv(userId, filter, requestedSort, output);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"luxspend-transactions.csv\"")
                .body(body);
    }

    @GetMapping("/{transactionId}")
    public TransactionResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID transactionId
    ) {
        return transactionService.get(userId(jwt), transactionId);
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TransactionRequest request
    ) {
        TransactionResponse transaction = transactionService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/transactions/" + transaction.id())).body(transaction);
    }

    @PutMapping("/{transactionId}")
    public TransactionResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID transactionId,
            @Valid @RequestBody TransactionRequest request
    ) {
        return transactionService.update(userId(jwt), transactionId, request);
    }

    @DeleteMapping("/{transactionId}")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID transactionId
    ) {
        transactionService.archive(userId(jwt), transactionId);
        return ResponseEntity.noContent().build();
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

    private static TransactionFilter toFilter(
            TransactionType type,
            LocalDate from,
            LocalDate to,
            UUID categoryId,
            UUID accountId,
            PaymentMode paymentMode,
            String query,
            BigDecimal minimumAmount,
            BigDecimal maximumAmount
    ) {
        return new TransactionFilter(
                type,
                from,
                to,
                categoryId,
                accountId,
                paymentMode,
                query,
                minimumAmount,
                maximumAmount
        );
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
