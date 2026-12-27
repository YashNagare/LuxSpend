package com.luxspend.backend.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.account.AccountRepository;
import com.luxspend.backend.settings.dto.UserSettingsRequest;
import com.luxspend.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class UserSettingsServiceTest {

    @Test
    void missingSettingsReturnDocumentedDisplayDefaultsWithoutPersisting() {
        UserSettingsRepository repository = mock(UserSettingsRepository.class);
        UUID userId = UUID.randomUUID();
        when(repository.findById(userId)).thenReturn(Optional.empty());
        UserSettingsService service = new UserSettingsService(
                repository,
                mock(AccountRepository.class),
                mock(UserRepository.class)
        );

        var settings = service.get(userId);

        assertEquals(Theme.SYSTEM, settings.theme());
        assertEquals(DateFormat.ISO, settings.dateFormat());
        assertEquals("INR", settings.currency());
        assertEquals("Asia/Kolkata", settings.timezone());
        assertNull(settings.defaultAccountId());
    }

    @Test
    void defaultAccountMustBelongToTheAuthenticatedUser() {
        UserSettingsRepository settingsRepository = mock(UserSettingsRepository.class);
        AccountRepository accountRepository = mock(AccountRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        UUID userId = UUID.randomUUID();
        UUID otherUsersAccountId = UUID.randomUUID();
        when(userRepository.existsById(userId)).thenReturn(true);
        when(accountRepository.findByIdAndUser_Id(otherUsersAccountId, userId)).thenReturn(Optional.empty());
        UserSettingsService service = new UserSettingsService(settingsRepository, accountRepository, userRepository);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.update(
                        userId,
                        new UserSettingsRequest(Theme.DARK, DateFormat.DAY_MONTH_YEAR, otherUsersAccountId, null)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
