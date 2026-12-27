package com.luxspend.backend.settings;

import java.util.UUID;

import com.luxspend.backend.account.Account;
import com.luxspend.backend.account.AccountRepository;
import com.luxspend.backend.settings.dto.UserSettingsRequest;
import com.luxspend.backend.settings.dto.UserSettingsResponse;
import com.luxspend.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserSettingsService {

    private static final String CURRENCY = "INR";
    private static final String TIMEZONE = "Asia/Kolkata";
    private static final Theme DEFAULT_THEME = Theme.SYSTEM;
    private static final DateFormat DEFAULT_DATE_FORMAT = DateFormat.ISO;

    private final UserSettingsRepository settingsRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;

    public UserSettingsService(
            UserSettingsRepository settingsRepository,
            AccountRepository accountRepository,
            UserRepository userRepository
    ) {
        this.settingsRepository = settingsRepository;
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserSettingsResponse get(UUID userId) {
        return settingsRepository.findById(userId)
                .map(UserSettingsService::toResponse)
                .orElseGet(() -> new UserSettingsResponse(
                        DEFAULT_THEME,
                        DEFAULT_DATE_FORMAT,
                        null,
                        null,
                        CURRENCY,
                        TIMEZONE
                ));
    }

    @Transactional
    public UserSettingsResponse update(UUID userId, UserSettingsRequest request) {
        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (request.defaultAccountId() != null) {
            Account account = accountRepository.findByIdAndUser_Id(request.defaultAccountId(), userId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Default account must belong to the authenticated user."
                    ));
            if (account.isArchived()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Default account must be active.");
            }
        }
        UserSettings settings = settingsRepository.findById(userId)
                .orElseGet(() -> new UserSettings(
                        userId,
                        request.theme(),
                        request.dateFormat(),
                        request.defaultAccountId(),
                        request.defaultPaymentMode()
                ));
        settings.update(
                request.theme(),
                request.dateFormat(),
                request.defaultAccountId(),
                request.defaultPaymentMode()
        );
        return toResponse(settingsRepository.save(settings));
    }

    private static UserSettingsResponse toResponse(UserSettings settings) {
        return new UserSettingsResponse(
                settings.getTheme(),
                settings.getDateFormat(),
                settings.getDefaultAccountId(),
                settings.getDefaultPaymentMode(),
                CURRENCY,
                TIMEZONE
        );
    }
}
