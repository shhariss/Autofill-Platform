package com.hhs.autofill_application.security.Service;

import com.hhs.autofill_application.common.exception.InvalidRefreshTokenException;
import com.hhs.autofill_application.security.common.SecurityConstants;
import com.hhs.autofill_application.security.dto.IssuedAccessToken;
import com.hhs.autofill_application.security.entity.AuthSession;
import com.hhs.autofill_application.security.entity.RefreshToken;
import com.hhs.autofill_application.security.repository.AuthSessionRepository;
import com.hhs.autofill_application.security.repository.RefreshTokenRepository;
import com.hhs.autofill_application.user.dto.LoginResponse;
import com.hhs.autofill_application.user.entity.AppUser;
import com.hhs.autofill_application.user.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    private final AppUserRepository userRepository;
    private final AuthSessionRepository sessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AccessTokenService accessTokenService;
    private final OpaqueTokenCodec tokenCodec;
    private final TransactionTemplate transactionTemplate;

    @Transactional
    public LoginResponse startSession(Long userId) {
        AppUser user = userRepository.findById(userId)
                .filter(AppUser::isEnabled)
                .orElseThrow(() -> {
                    log.debug("Cannot start login session for user id: {}", userId);
                    return new IllegalStateException("Cannot start login session.");
                });

        Instant now = Instant.now();

        // 1. Create the login session.
        AuthSession session = new AuthSession();

        session.setId(UUID.randomUUID().toString());
        session.setUser(user);
        session.setExpiresAt(now.plus(SecurityConstants.AUTH_SESSION_LIFETIME));

        sessionRepository.save(session);

        // 2. Generate and persist the refresh-token hash.
        String rawRefreshToken = createRefreshToken(session);

        // 3. Issue a short-lived access token for the same session.
        IssuedAccessToken accessToken = accessTokenService.issue(session);

        // 4. Return the raw credentials to the caller once.
        return new LoginResponse(
                accessToken.value(),
                "Bearer",
                accessToken.expiresInSeconds(),
                rawRefreshToken,
                SecurityConstants.AUTH_SESSION_LIFETIME.toSeconds()
        );
    }

    private String createRefreshToken(AuthSession session) {
        String rawToken = tokenCodec.generate();
        RefreshToken token = new RefreshToken();

        token.setSession(session);
        token.setTokenHash(tokenCodec.hash(rawToken));

        refreshTokenRepository.save(token);
        return rawToken;
    }

    public LoginResponse rotate(String rawRefreshToken) {
        String hash = tokenCodec.hash(rawRefreshToken);

        // Discover which session to lock. Do not trust this initial
        // lookup as a final token-validity decision.
        String sessionId = refreshTokenRepository.findSessionIdByHash(hash)
                .orElseThrow(InvalidRefreshTokenException::new);

        LoginResponse response = transactionTemplate.execute(status -> {
            // Serialize refresh and logout operations for this session.
            AuthSession session = sessionRepository.findLockedById(sessionId).orElse(null);

            if (session == null)
                return null;

            // Re-read the token AFTER acquiring the session lock.
            RefreshToken token = refreshTokenRepository.findByTokenHash(hash).orElse(null);

            if (token == null || !sessionId.equals(token.getSession().getId()))
                return null;

            Instant now = Instant.now();

            // An already-consumed token indicates possible replay.
            if (token.getConsumedAt() != null) {
                if (session.getRevokedAt() == null)
                    session.setRevokedAt(now);

                return null;
            }

            if (session.getRevokedAt() != null
                    || !session.getExpiresAt().isAfter(now)
                    || !session.getUser().isEnabled()
            ) {
                return null;
            }

            // Consume the old credential before issuing replacements.
            token.setConsumedAt(now);

            String newRefreshToken = createRefreshToken(session);

            IssuedAccessToken accessToken = accessTokenService.issue(session);

            return new LoginResponse(
                    accessToken.value(),
                    "Bearer",
                    accessToken.expiresInSeconds(),
                    newRefreshToken,
                    Duration.between(now, session.getExpiresAt()).toSeconds()
            );
        });

        // This happens AFTER TransactionTemplate commits its changes.
        // Throwing here cannot roll back a replay-triggered revocation.
        if (response == null) {
            log.debug("Cannot rotate refresh token.");
            throw new InvalidRefreshTokenException();
        }

        return response;
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        String hash = tokenCodec.hash(rawRefreshToken);

        // An unknown token cannot identify a session to revoke.
        Optional<String> sessionId = refreshTokenRepository.findSessionIdByHash(hash);

        if (sessionId.isEmpty())
            return;

        // Lock the session so logout and refresh cannot modify it concurrently.
        AuthSession session = sessionRepository.findLockedById(sessionId.get()).orElse(null);

        if (session == null)
            return;

        // Recheck the submitted token after acquiring the session lock.
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash).orElse(null);

        if (token == null || !session.getId().equals(token.getSession().getId()))
            return;

        // Revoking the session invalidates its access and refresh tokens.
        if (session.getRevokedAt() == null)
            session.setRevokedAt(Instant.now());
    }
}
