package com.hhs.autofill_application.security.dto;

import com.hhs.autofill_application.security.common.SecurityConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshRequest(
        @NotBlank
        @Size(max = SecurityConstants.REFRESH_REQUEST_TOKEN_MAX_SIZE)
        String refreshToken
) { }
