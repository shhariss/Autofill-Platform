package com.hhs.autofill_application.security.principal;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;

public final class AuthenticatedUserId {
    private AuthenticatedUserId() {}

    public static Long from(OAuth2AuthenticatedPrincipal principal) {
        if (principal == null)
            throw new AuthenticationCredentialsNotFoundException("Authentication is required.");

        try {
            long userId = Long.parseLong(principal.getName());

            if (userId <= 0)
                throw new IllegalStateException("Invalid authenticated user ID.");

            return userId;
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Authenticated principal contains an invalid user ID.", exception);
        }
    }
}
