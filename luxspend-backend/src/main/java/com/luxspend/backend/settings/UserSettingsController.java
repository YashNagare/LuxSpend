package com.luxspend.backend.settings;

import java.util.UUID;

import com.luxspend.backend.settings.dto.UserSettingsRequest;
import com.luxspend.backend.settings.dto.UserSettingsResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settings")
public class UserSettingsController {

    private final UserSettingsService settingsService;

    public UserSettingsController(UserSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public UserSettingsResponse get(@AuthenticationPrincipal Jwt jwt) {
        return settingsService.get(userId(jwt));
    }

    @PutMapping
    public UserSettingsResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UserSettingsRequest request
    ) {
        return settingsService.update(userId(jwt), request);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
