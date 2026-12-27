package com.luxspend.backend.subscription;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.subscription.dto.BillPaymentRequest;
import com.luxspend.backend.subscription.dto.BillPaymentResponse;
import com.luxspend.backend.subscription.dto.BillResponse;
import com.luxspend.backend.transaction.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bills")
public class BillController {

    private final SubscriptionService subscriptionService;

    public BillController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping
    public PageResponse<BillResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "dueDate,asc") String sort
    ) {
        return subscriptionService.listBills(
                SubscriptionController.userId(jwt),
                from,
                to,
                SubscriptionController.pageable(page, size, sort)
        );
    }

    @GetMapping("/{billId}")
    public BillResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID billId) {
        return subscriptionService.getBill(SubscriptionController.userId(jwt), billId);
    }

    @PostMapping("/{billId}/payment")
    public ResponseEntity<BillPaymentResponse> pay(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID billId,
            @Valid @RequestBody BillPaymentRequest request
    ) {
        BillPaymentResponse response = subscriptionService.payBill(
                SubscriptionController.userId(jwt),
                billId,
                request
        );
        if (response.created()) {
            return ResponseEntity.created(URI.create("/api/v1/bills/" + billId)).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{billId}")
    public ResponseEntity<Void> archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID billId) {
        subscriptionService.archiveBill(SubscriptionController.userId(jwt), billId);
        return ResponseEntity.noContent().build();
    }
}
