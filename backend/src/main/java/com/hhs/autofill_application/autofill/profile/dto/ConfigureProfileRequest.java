package com.hhs.autofill_application.autofill.profile.dto;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.autofill.profile.enums.ProfileScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record ConfigureProfileRequest(
        @NotNull
        ProfileScope scope,

        @NotNull
        Boolean enabled,

        @NotNull
        Set<@NotBlank @Size(max = AutofillLimits.PAGE_ORIGIN_MAX) String> websiteOrigins
) { }
