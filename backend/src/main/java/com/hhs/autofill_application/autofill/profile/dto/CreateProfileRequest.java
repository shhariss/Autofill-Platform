package com.hhs.autofill_application.autofill.profile.dto;

import com.hhs.autofill_application.autofill.profile.common.ProfileConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProfileRequest(
        @NotBlank
        @Size(max = ProfileConstants.PROFILE_NAME_MAX)
        String name
) { }
