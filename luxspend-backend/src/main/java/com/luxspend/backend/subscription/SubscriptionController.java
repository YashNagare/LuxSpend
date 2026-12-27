package com.luxspend.backend.subscription;

import java.net.URI;
import java.util.UUID;

import com.luxspend.backend.subscription.dto.SubscriptionRequest;
import com.luxspend.backend.subscription.dto.SubscriptionResponse;
import com.luxspend.backend.subscription.dto.SubscriptionStatusRequest;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping
    public PageResponse<SubscriptionResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean includeArchived,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name,asc") String sort
    ) {
        return subscriptionService.listSubscriptions(userId(jwt), includeArchived, pageable(page, size, sort));
    }

    @PostMapping
    public ResponseEntity<SubscriptionResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SubscriptionRequest request
    ) {
        SubscriptionResponse subscription = subscriptionService.createSubscription(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/subscriptions/" + subscription.id())).body(subscription);
    }

    @GetMapping("/{subscriptionId}")
    public SubscriptionResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID subscriptionId
    ) {
        return subscriptionService.getSubscription(userId(jwt), subscriptionId);
    }

    @PutMapping("/{subscriptionId}")
    public SubscriptionResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID subscriptionId,
            @Valid @RequestBody SubscriptionRequest request
    ) {
        return subscriptionService.updateSubscription(userId(jwt), subscriptionId, request);
    }

    @PatchMapping("/{subscriptionId}/status")
    public SubscriptionResponse changeStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID subscriptionId,
            @Valid @RequestBody SubscriptionStatusRequest request
    ) {
        return subscriptionService.changeStatus(userId(jwt), subscriptionId, request.status());
    }

    @DeleteMapping("/{subscriptionId}")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID subscriptionId
    ) {
        subscriptionService.archiveSubscription(userId(jwt), subscriptionId);
        return ResponseEntity.noContent().build();
    }

    static Pageable pageable(int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be nonnegative and size must be 1-100.");
        }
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
        return PageRequest.of(page, size, Sort.by(direction, parts[0]));
    }

    static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
