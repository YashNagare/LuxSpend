package com.luxspend.backend.support;

import java.net.URI;
import java.util.UUID;

import com.luxspend.backend.support.dto.CreateSupportTicketRequest;
import com.luxspend.backend.support.dto.SupportTicketResponse;
import com.luxspend.backend.transaction.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/support/tickets")
public class SupportTicketController {

    private final SupportTicketService ticketService;

    public SupportTicketController(SupportTicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public PageResponse<SupportTicketResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be nonnegative and size must be 1-100.");
        }
        return ticketService.list(userId(jwt), PageRequest.of(page, size));
    }

    @GetMapping("/{ticketId}")
    public SupportTicketResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId) {
        return ticketService.get(userId(jwt), ticketId);
    }

    @PostMapping
    public ResponseEntity<SupportTicketResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateSupportTicketRequest request
    ) {
        SupportTicketResponse ticket = ticketService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/support/tickets/" + ticket.id())).body(ticket);
    }

    @PostMapping("/{ticketId}/close")
    public ResponseEntity<Void> close(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId) {
        ticketService.close(userId(jwt), ticketId);
        return ResponseEntity.noContent().build();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
