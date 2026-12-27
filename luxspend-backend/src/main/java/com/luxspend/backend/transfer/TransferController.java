package com.luxspend.backend.transfer;

import java.net.URI;
import java.util.UUID;

import com.luxspend.backend.transaction.dto.PageResponse;
import com.luxspend.backend.transfer.dto.TransferRequest;
import com.luxspend.backend.transfer.dto.TransferResponse;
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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping
    public PageResponse<TransferResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "transferDate,desc") String sort
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be nonnegative and size must be 1-100.");
        }
        return transferService.list(userId(jwt), PageRequest.of(page, size, parseSort(sort)));
    }

    @GetMapping("/{transferId}")
    public TransferResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID transferId
    ) {
        return transferService.get(userId(jwt), transferId);
    }

    @PostMapping
    public ResponseEntity<TransferResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request
    ) {
        TransferService.TransferCreation result = transferService.create(userId(jwt), idempotencyKey, request);
        if (!result.created()) {
            return ResponseEntity.ok(result.transfer());
        }
        URI location = URI.create("/api/v1/transfers/" + result.transfer().id());
        return ResponseEntity.created(location).body(result.transfer());
    }

    @PutMapping("/{transferId}")
    public TransferResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID transferId,
            @Valid @RequestBody TransferRequest request
    ) {
        return transferService.update(userId(jwt), transferId, request);
    }

    @DeleteMapping("/{transferId}")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID transferId
    ) {
        transferService.archive(userId(jwt), transferId);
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

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
