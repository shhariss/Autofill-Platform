package com.hhs.autofill_application.security.Service;

import com.hhs.autofill_application.security.principal.AppUserPrincipal;
import com.hhs.autofill_application.user.dto.LoginRequest;
import com.hhs.autofill_application.user.dto.LoginResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthenticationService {
    private final AuthenticationManager authenticationManager;
    private final RefreshTokenService refreshTokenService;

    public LoginResponse login(LoginRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);

        Authentication authentication;

        try {
            // Spring Security verifies the password using our DatabaseUserDetailsService and configured
            // PasswordEncoder.
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.password())
            );
        } catch (AuthenticationException exception) {
            // Never reveal whether the email or password was incorrect.
            log.error("AuthenticationException: ", exception);
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password."
            );
        }

        // Issue a token only after Spring Security authenticates the account.
        if (!(authentication.getPrincipal() instanceof AppUserPrincipal principal)) {
            log.error("Unexpected authentication principal: {}", authentication.getPrincipal());
            throw new IllegalStateException("Unexpected authentication principal.");
        }

        // A new login creates a new session.
        return refreshTokenService.startSession(principal.getId());
    }
}
