package com.hhs.autofill_application.security.Service;

import com.hhs.autofill_application.security.entity.AccessToken;
import com.hhs.autofill_application.security.entity.AuthSession;
import com.hhs.autofill_application.security.repository.AccessTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@NullMarked
@Slf4j
@Service
@RequiredArgsConstructor
public class DatabaseOpaqueTokenIntrospector implements OpaqueTokenIntrospector {
    private final AccessTokenRepository accessTokenRepository;
    private final OpaqueTokenCodec tokenCodec;

    @Override
    @Transactional(readOnly = true)
    public OAuth2AuthenticatedPrincipal introspect(String rawToken) {
        // Never query for the raw bearer token. Only its SHA-256 digest is stored.
        String tokenHash = tokenCodec.hash(rawToken);

        AccessToken token = accessTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> {
                    log.debug("Access token with hash {} is not found in the database.", tokenHash);
                    return new BadOpaqueTokenException("Invalid access token.");
                });

        AuthSession session = token.getSession();
        Instant now = Instant.now();

        // A known token is not necessarily an active token.
        if (token.getRevokedAt() != null
                || !token.getExpiresAt().isAfter(now)
                || session.getRevokedAt() != null
                || !session.getExpiresAt().isAfter(now)
                || !session.getUser().isEnabled()
        ) {
            log.debug("Token or session errors found for user: {}.", session.getUser().getId());
            throw new BadOpaqueTokenException("Invalid access token.");
        }

        String userId = session.getUser().getId().toString();

        return new DefaultOAuth2AuthenticatedPrincipal(
                userId,
                Map.of("sub", userId),
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
    }
}
