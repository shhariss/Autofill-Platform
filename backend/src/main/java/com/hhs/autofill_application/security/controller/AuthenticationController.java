package com.hhs.autofill_application.security.controller;

import com.hhs.autofill_application.security.Service.AuthenticationService;
import com.hhs.autofill_application.security.Service.RefreshTokenService;
import com.hhs.autofill_application.security.dto.RefreshRequest;
import com.hhs.autofill_application.user.dto.CurrentUserResponse;
import com.hhs.autofill_application.user.dto.LoginRequest;
import com.hhs.autofill_application.user.dto.LoginResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {
    private final AuthenticationService authenticationService;
    private final RefreshTokenService refreshTokenService;

    @PostMapping("/login")
    public LoginResponse login(
            @Valid
            @RequestBody
            LoginRequest request
    ) {
        return authenticationService.login(request);
    }

    @GetMapping("/me")
    public CurrentUserResponse currentUser(
            @AuthenticationPrincipal
            OAuth2AuthenticatedPrincipal principal
    ) {
        // Spring Security verified the token before calling this method.
        return new CurrentUserResponse(Long.valueOf(principal.getName()));
    }

    @PostMapping("/refresh")
    public LoginResponse refresh(
            @Valid
            @RequestBody
            RefreshRequest request
    ) {
        return refreshTokenService.rotate(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @Valid
            @RequestBody
            RefreshRequest request
    ) {
        refreshTokenService.logout(request.refreshToken());
    }
}
