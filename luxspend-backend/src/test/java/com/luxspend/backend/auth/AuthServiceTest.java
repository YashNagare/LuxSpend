package com.luxspend.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import com.luxspend.backend.auth.dto.RegisterRequest;
import com.luxspend.backend.auth.dto.ChangePasswordRequest;
import com.luxspend.backend.auth.dto.LoginRequest;
import com.luxspend.backend.auth.dto.UpdateProfileRequest;
import com.luxspend.backend.category.DefaultCategoryInitializer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AuthServiceTest {

    @Test
    void changingPasswordUpdatesTheHashAndRevokesAllRefreshSessions() {
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        TokenService tokenService = mock(TokenService.class);
        AuthProperties authProperties = mock(AuthProperties.class);
        DefaultCategoryInitializer defaultCategoryInitializer = mock(DefaultCategoryInitializer.class);
        AuthService service = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                tokenService,
                authProperties,
                defaultCategoryInitializer
        );
        UUID userId = UUID.randomUUID();
        AppUser user = new AppUser("user@example.test", "Test User", "old-password-hash");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "old-password-hash")).thenReturn(true);
        when(passwordEncoder.matches("new-password-value", "old-password-hash")).thenReturn(false);
        when(passwordEncoder.encode("new-password-value")).thenReturn("new-password-hash");

        service.changePassword(
                userId,
                new ChangePasswordRequest("current-password", "new-password-value")
        );

        assertEquals("new-password-hash", user.getPasswordHash());
        verify(refreshTokenRepository).revokeActiveTokensForUser(userId);
    }

    @Test
    void registrationNormalizesEmailAndStoresOnlyARefreshTokenHash() throws Exception {
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        TokenService tokenService = mock(TokenService.class);
        AuthProperties authProperties = mock(AuthProperties.class);
        DefaultCategoryInitializer defaultCategoryInitializer = mock(DefaultCategoryInitializer.class);
        when(passwordEncoder.encode(anyString())).thenReturn("bcrypt-password-hash");

        AuthService service = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                tokenService,
                authProperties,
                defaultCategoryInitializer
        );
        Instant now = Instant.parse("2026-12-21T00:00:00Z");
        UUID sessionId = UUID.randomUUID();
        String refreshToken = "one-time-refresh-token";
        when(userRepository.existsByEmail("person@example.test")).thenReturn(false);
        when(userRepository.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(tokenService.now()).thenReturn(now);
        when(tokenService.newSessionId()).thenReturn(sessionId);
        when(tokenService.newRefreshToken()).thenReturn(refreshToken);
        when(tokenService.createAccessToken(any(AppUser.class))).thenReturn("access-token");
        when(authProperties.accessTokenTtl()).thenReturn(Duration.ofMinutes(15));
        when(authProperties.refreshTokenTtl()).thenReturn(Duration.ofDays(30));

        AuthService.IssuedSession created = service.register(new RegisterRequest(
                " Person@Example.Test ",
                "Person",
                "a-long-password"
        ));

        assertEquals(refreshToken, created.refreshToken());
        ArgumentCaptor<AppUser> savedUser = ArgumentCaptor.forClass(AppUser.class);
        verify(userRepository).saveAndFlush(savedUser.capture());
        assertEquals("person@example.test", savedUser.getValue().getEmail());
        assertEquals("bcrypt-password-hash", savedUser.getValue().getPasswordHash());
        ArgumentCaptor<RefreshToken> savedRefreshToken = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(savedRefreshToken.capture());
        assertEquals(hash(refreshToken), savedRefreshToken.getValue().getTokenHash());
        assertEquals(sessionId, savedRefreshToken.getValue().getSessionId());
    }

    @Test
    void refreshRotatesTheStoredHashAndPreservesTheSessionExpiry() throws Exception {
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        TokenService tokenService = mock(TokenService.class);
        AuthProperties authProperties = mock(AuthProperties.class);
        DefaultCategoryInitializer defaultCategoryInitializer = mock(DefaultCategoryInitializer.class);
        when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");

        AuthService service = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                tokenService,
                authProperties,
                defaultCategoryInitializer
        );
        Instant now = Instant.parse("2026-12-21T00:00:00Z");
        Instant sessionExpiry = now.plus(Duration.ofDays(30));
        AppUser user = new AppUser("user@example.test", "Test User", "password-hash");
        UUID sessionId = UUID.randomUUID();
        String oldToken = "old-refresh-token";
        String nextToken = "new-refresh-token";
        RefreshToken current = new RefreshToken(sessionId, user, hash(oldToken), sessionExpiry);

        when(tokenService.now()).thenReturn(now);
        when(tokenService.newRefreshToken()).thenReturn(nextToken);
        when(tokenService.createAccessToken(user)).thenReturn("access-token");
        when(authProperties.accessTokenTtl()).thenReturn(Duration.ofMinutes(15));
        when(refreshTokenRepository.findByTokenHashForUpdate(hash(oldToken))).thenReturn(Optional.of(current));
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Optional<AuthService.IssuedSession> refreshed = service.refresh(oldToken);

        assertTrue(refreshed.isPresent());
        assertEquals(nextToken, refreshed.orElseThrow().refreshToken());
        assertEquals(sessionExpiry, refreshed.orElseThrow().refreshExpiresAt());
        assertEquals(now, current.getRevokedAt());

        ArgumentCaptor<RefreshToken> savedTokens = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository, times(2)).save(savedTokens.capture());
        RefreshToken replacement = savedTokens.getAllValues().get(1);
        assertEquals(hash(nextToken), replacement.getTokenHash());
        assertEquals(sessionId, replacement.getSessionId());
        assertEquals(sessionExpiry, replacement.getExpiresAt());
    }

    @Test
    void reusingARevokedRefreshTokenRevokesTheRestOfItsSession() throws Exception {
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        TokenService tokenService = mock(TokenService.class);
        AuthProperties authProperties = mock(AuthProperties.class);
        DefaultCategoryInitializer defaultCategoryInitializer = mock(DefaultCategoryInitializer.class);
        when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");

        AuthService service = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                tokenService,
                authProperties,
                defaultCategoryInitializer
        );
        Instant now = Instant.parse("2026-12-21T00:00:00Z");
        AppUser user = new AppUser("user@example.test", "Test User", "password-hash");
        UUID sessionId = UUID.randomUUID();
        RefreshToken revoked = new RefreshToken(
                sessionId,
                user,
                hash("replayed-token"),
                now.plus(Duration.ofDays(30))
        );
        revoked.revoke(now.minusSeconds(1));
        when(tokenService.now()).thenReturn(now);
        when(refreshTokenRepository.findByTokenHashForUpdate(hash("replayed-token")))
                .thenReturn(Optional.of(revoked));

        assertTrue(service.refresh("replayed-token").isEmpty());

        verify(refreshTokenRepository).revokeActiveTokensForSession(sessionId);
    }

    @Test
    void loginNormalizesEmailAndCreatesARefreshSession() {
        AuthTestFixture fixture = fixture();
        AppUser user = new AppUser("person@example.test", "Person", "password-hash");
        Instant now = Instant.parse("2026-12-21T00:00:00Z");
        UUID sessionId = UUID.randomUUID();
        String refreshToken = "new-refresh-token";
        when(fixture.userRepository().findByEmail("person@example.test")).thenReturn(Optional.of(user));
        when(fixture.passwordEncoder().matches("correct-password", "password-hash")).thenReturn(true);
        when(fixture.tokenService().now()).thenReturn(now);
        when(fixture.tokenService().newSessionId()).thenReturn(sessionId);
        when(fixture.tokenService().newRefreshToken()).thenReturn(refreshToken);
        when(fixture.tokenService().createAccessToken(user)).thenReturn("access-token");
        when(fixture.authProperties().accessTokenTtl()).thenReturn(Duration.ofMinutes(15));
        when(fixture.authProperties().refreshTokenTtl()).thenReturn(Duration.ofDays(30));

        AuthService.IssuedSession issued = fixture.service().login(
                new LoginRequest(" Person@Example.Test ", "correct-password")
        );

        assertEquals(refreshToken, issued.refreshToken());
        assertEquals("access-token", issued.response().accessToken());
        assertEquals(now.plus(Duration.ofDays(30)), issued.refreshExpiresAt());
        verify(fixture.refreshTokenRepository()).save(any(RefreshToken.class));
    }

    @Test
    void loginUsesTheSameUnauthorizedResponseForUnknownEmailAndWrongPassword() {
        AuthTestFixture fixture = fixture();
        AppUser user = new AppUser("person@example.test", "Person", "password-hash");
        when(fixture.userRepository().findByEmail("unknown@example.test")).thenReturn(Optional.empty());
        when(fixture.userRepository().findByEmail("person@example.test")).thenReturn(Optional.of(user));
        when(fixture.passwordEncoder().matches("incorrect-password", "dummy-password-hash")).thenReturn(false);
        when(fixture.passwordEncoder().matches("incorrect-password", "password-hash")).thenReturn(false);

        ResponseStatusException unknownEmail = assertThrows(
                ResponseStatusException.class,
                () -> fixture.service().login(new LoginRequest("unknown@example.test", "incorrect-password"))
        );
        ResponseStatusException wrongPassword = assertThrows(
                ResponseStatusException.class,
                () -> fixture.service().login(new LoginRequest("person@example.test", "incorrect-password"))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, unknownEmail.getStatusCode());
        assertEquals(unknownEmail.getReason(), wrongPassword.getReason());
        verify(fixture.refreshTokenRepository(), never()).save(any(RefreshToken.class));
        verify(fixture.tokenService(), never()).newSessionId();
    }

    @Test
    void expiredRefreshTokenRevokesItsRemainingSessionTokens() throws Exception {
        AuthTestFixture fixture = fixture();
        Instant now = Instant.parse("2026-12-21T00:00:00Z");
        UUID sessionId = UUID.randomUUID();
        String expiredToken = "expired-refresh-token";
        RefreshToken token = new RefreshToken(
                sessionId,
                new AppUser("person@example.test", "Person", "password-hash"),
                hash(expiredToken),
                now.minusSeconds(1)
        );
        when(fixture.tokenService().now()).thenReturn(now);
        when(fixture.refreshTokenRepository().findByTokenHashForUpdate(hash(expiredToken)))
                .thenReturn(Optional.of(token));

        assertTrue(fixture.service().refresh(expiredToken).isEmpty());

        verify(fixture.refreshTokenRepository()).revokeActiveTokensForSession(sessionId);
        verify(fixture.refreshTokenRepository(), never()).save(any(RefreshToken.class));
    }

    @Test
    void logoutRevokesTheRefreshTokenSession() throws Exception {
        AuthTestFixture fixture = fixture();
        UUID sessionId = UUID.randomUUID();
        String rawToken = "logout-refresh-token";
        RefreshToken token = new RefreshToken(
                sessionId,
                new AppUser("person@example.test", "Person", "password-hash"),
                hash(rawToken),
                Instant.parse("2027-01-20T00:00:00Z")
        );
        when(fixture.refreshTokenRepository().findByTokenHashForUpdate(hash(rawToken)))
                .thenReturn(Optional.of(token));

        fixture.service().logout(rawToken);

        verify(fixture.refreshTokenRepository()).revokeActiveTokensForSession(sessionId);
    }

    @Test
    void profileUpdateTrimsDisplayName() {
        AuthTestFixture fixture = fixture();
        UUID userId = UUID.randomUUID();
        AppUser user = new AppUser("person@example.test", "Before", "password-hash");
        when(fixture.userRepository().findById(userId)).thenReturn(Optional.of(user));

        var response = fixture.service().updateProfile(userId, new UpdateProfileRequest("  Updated Name  "));

        assertEquals("Updated Name", user.getDisplayName());
        assertEquals("Updated Name", response.displayName());
    }

    @Test
    void registrationRejectsAnExistingEmailWithoutCreatingASession() {
        AuthTestFixture fixture = fixture();
        when(fixture.userRepository().existsByEmail("person@example.test")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> fixture.service().register(new RegisterRequest(
                        "Person@Example.Test",
                        "Person",
                        "a-long-password"
                ))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(fixture.userRepository(), never()).saveAndFlush(any(AppUser.class));
        verify(fixture.refreshTokenRepository(), never()).save(any(RefreshToken.class));
    }

    @Test
    void changingPasswordWithAnIncorrectCurrentPasswordDoesNotRevokeSessions() {
        AuthTestFixture fixture = fixture();
        UUID userId = UUID.randomUUID();
        AppUser user = new AppUser("person@example.test", "Person", "password-hash");
        when(fixture.userRepository().findById(userId)).thenReturn(Optional.of(user));
        when(fixture.passwordEncoder().matches("incorrect-current", "password-hash")).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> fixture.service().changePassword(
                        userId,
                        new ChangePasswordRequest("incorrect-current", "a-new-password")
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("password-hash", user.getPasswordHash());
        verify(fixture.refreshTokenRepository(), never()).revokeActiveTokensForUser(userId);
    }

    private static AuthTestFixture fixture() {
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        TokenService tokenService = mock(TokenService.class);
        AuthProperties authProperties = mock(AuthProperties.class);
        when(passwordEncoder.encode(anyString())).thenReturn("dummy-password-hash");
        AuthService service = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                tokenService,
                authProperties,
                mock(DefaultCategoryInitializer.class)
        );
        return new AuthTestFixture(
                service,
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                tokenService,
                authProperties
        );
    }

    private record AuthTestFixture(
            AuthService service,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            AuthProperties authProperties
    ) {
    }

    private static String hash(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}
