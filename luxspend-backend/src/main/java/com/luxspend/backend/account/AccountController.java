package com.luxspend.backend.account;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.account.dto.AccountResponse;
import com.luxspend.backend.account.dto.CreateAccountRequest;
import com.luxspend.backend.account.dto.UpdateAccountRequest;
import jakarta.validation.Valid;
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

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public List<AccountResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return accountService.list(userId(jwt), includeArchived);
    }

    @GetMapping("/{accountId}")
    public AccountResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID accountId
    ) {
        return accountService.get(userId(jwt), accountId);
    }

    @PostMapping
    public ResponseEntity<AccountResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateAccountRequest request
    ) {
        AccountResponse account = accountService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/accounts/" + account.id())).body(account);
    }

    @PutMapping("/{accountId}")
    public AccountResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID accountId,
            @Valid @RequestBody UpdateAccountRequest request
    ) {
        return accountService.update(userId(jwt), accountId, request);
    }

    @DeleteMapping("/{accountId}")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID accountId
    ) {
        accountService.archive(userId(jwt), accountId);
        return ResponseEntity.noContent().build();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
