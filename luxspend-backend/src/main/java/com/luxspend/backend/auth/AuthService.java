package com.luxspend.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import com.luxspend.backend.auth.dto.AuthResponse;
import com.luxspend.backend.auth.dto.ChangePasswordRequest;
import com.luxspend.backend.auth.dto.LoginRequest;
import com.luxspend.backend.auth.dto.RegisterRequest;
import com.luxspend.backend.auth.dto.UpdateProfileRequest;
import com.luxspend.backend.auth.dto.UserResponse;
import com.luxspend.backend.category.DefaultCategoryInitializer;
import com.luxspend.backend.user.AppUser;
import com.luxspend.backend.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private static final Logger LOG = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AuthProperties authProperties;
    private final DefaultCategoryInitializer defaultCategoryInitializer;
    private final String dummyPasswordHash;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            AuthProperties authProperties,
            DefaultCategoryInitializer defaultCategoryInitializer
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.authProperties = authProperties;
        this.defaultCategoryInitializer = defaultCategoryInitializer;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public IssuedSession register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        validatePasswordByteLength(request.password());
        AppUser user;
        try {
            user = userRepository.saveAndFlush(new AppUser(
                    email,
                    request.displayName().trim(),
                    passwordEncoder.encode(request.password())
            ));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        defaultCategoryInitializer.initializeFor(user);
        logSecurityEvent("auth.register.success", user.getId());
        return createSession(user, tokenService.newSessionId(), tokenService.now().plus(authProperties.refreshTokenTtl()));
    }

    @Transactional
    public IssuedSession login(LoginRequest request) {
        validatePasswordByteLength(request.password());
        String email = normalizeEmail(request.email());
        Optional<AppUser> foundUser = userRepository.findByEmail(email);
        AppUser user = foundUser.orElse(null);
        String passwordHash = user == null ? dummyPasswordHash : user.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), passwordHash);
        if (user == null || !passwordMatches) {
            LOG.warn("security_event=auth.login.failure");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        logSecurityEvent("auth.login.success", user.getId());
        return createSession(user, tokenService.newSessionId(), tokenService.now().plus(authProperties.refreshTokenTtl()));
    }

    @Transactional
    public Optional<IssuedSession> refresh(String rawRefreshToken) {
        String tokenHash = hashToken(rawRefreshToken);
        Optional<RefreshToken> found = refreshTokenRepository.findByTokenHashForUpdate(tokenHash);
        if (found.isEmpty()) {
            LOG.warn("security_event=auth.refresh.failure reason=invalid_or_unknown_token");
            return Optional.empty();
        }

        RefreshToken current = found.get();
        Instant now = tokenService.now();
        if (current.getRevokedAt() != null || !current.getExpiresAt().isAfter(now)) {
            refreshTokenRepository.revokeActiveTokensForSession(current.getSessionId());
            LOG.warn("security_event=auth.refresh.failure reason=revoked_or_expired userId={}", current.getUser().getId());
            return Optional.empty();
        }

        current.revoke(now);
        refreshTokenRepository.save(current);
        logSecurityEvent("auth.refresh.success", current.getUser().getId());
        return Optional.of(createSession(current.getUser(), current.getSessionId(), current.getExpiresAt()));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawRefreshToken))
                .ifPresent(token -> {
                    refreshTokenRepository.revokeActiveTokensForSession(token.getSessionId());
                    logSecurityEvent("auth.logout.success", token.getUser().getId());
                });
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return userRepository.findById(userId)
                .map(AuthService::toUserResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        user.setDisplayName(request.displayName().trim());
        return toUserResponse(user);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        validatePasswordByteLength(request.currentPassword());
        validatePasswordByteLength(request.newPassword());
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be different.");
        }
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeActiveTokensForUser(userId);
        logSecurityEvent("auth.password_change.success", userId);
    }

    private IssuedSession createSession(AppUser user, UUID sessionId, Instant expiresAt) {
        String rawRefreshToken = tokenService.newRefreshToken();
        refreshTokenRepository.save(new RefreshToken(
                sessionId,
                user,
                hashToken(rawRefreshToken),
                expiresAt
        ));
        AuthResponse response = new AuthResponse(
                tokenService.createAccessToken(user),
                authProperties.accessTokenTtl().toSeconds(),
                toUserResponse(user)
        );
        return new IssuedSession(response, rawRefreshToken, expiresAt);
    }

    private static UserResponse toUserResponse(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getCreatedAt());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static void logSecurityEvent(String event, UUID userId) {
        MDC.put("event", event);
        MDC.put("userId", userId.toString());
        LOG.info("security_event={}", event);
        MDC.remove("event");
        MDC.remove("userId");
    }

    private static void validatePasswordByteLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
        }
    }

    private static String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    public record IssuedSession(AuthResponse response, String refreshToken, Instant refreshExpiresAt) {
    }
}
