package com.hhs.autofill_application.security.Service;

import com.hhs.autofill_application.security.common.SecurityConstants;
import com.hhs.autofill_application.security.dto.IssuedAccessToken;
import com.hhs.autofill_application.security.entity.AccessToken;
import com.hhs.autofill_application.security.entity.AuthSession;
import com.hhs.autofill_application.security.repository.AccessTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccessTokenService {
    private static final Duration TOKEN_LIFETIME = SecurityConstants.ACCESS_TOKEN_LIFETIME;

    private final AccessTokenRepository accessTokenRepository;
    private final OpaqueTokenCodec tokenCodec;

    @Transactional
    public IssuedAccessToken issue(AuthSession session) {
        Instant now = Instant.now();

        if (session.getRevokedAt() != null
                || !session.getExpiresAt().isAfter(now)
                || !session.getUser().isEnabled()
        ) {
            log.debug("User with ID {}: session revoked.", session.getUser().getId());
            throw new IllegalStateException("Cannot issue an access token.");
        }

        String rawToken = tokenCodec.generate();
        AccessToken token = new AccessToken();

        token.setSession(session);
        token.setTokenHash(tokenCodec.hash(rawToken));

        Instant expiresAt = now.plus(TOKEN_LIFETIME);

        if (session.getExpiresAt().isBefore(expiresAt))
            expiresAt = session.getExpiresAt();

        token.setExpiresAt(expiresAt);

        accessTokenRepository.save(token);

        return new IssuedAccessToken(rawToken, Duration.between(now, expiresAt).toSeconds());
    }
}
