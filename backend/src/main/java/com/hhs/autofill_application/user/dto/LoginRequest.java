package com.hhs.autofill_application.user.dto;

import com.hhs.autofill_application.user.common.UserLimits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest (
        @NotBlank
        @Email
        @Size(max = UserLimits.MAX_EMAIL_LENGTH)
        String email,

        @NotBlank
        @Size(max = UserLimits.MAX_PASSWORD_LENGTH)
        String password
) { }
