package com.hhs.autofill_application.user.dto;

import com.hhs.autofill_application.user.common.UserLimits;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.nio.charset.StandardCharsets;

public record RegisterRequest(
        @NotBlank
        @Email
        @Size(max = UserLimits.MAX_EMAIL_LENGTH)
        String email,

        @NotBlank
        @Size(min = UserLimits.MIN_PASSWORD_LENGTH, max = UserLimits.MAX_PASSWORD_LENGTH)
        String password
) {
    @AssertTrue(message = "Password must not exceed 72 UTF-8 bytes.")
    public boolean isPasswordByteLengthValid() {
        // BCrypt has a 72-byte password limit, not a 72-character limit.
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
