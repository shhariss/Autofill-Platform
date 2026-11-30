package com.hhs.autofill_application.autofill.profile.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SaveProfileEntryRequest(
        @NotNull
        @Positive
        Long versionId,

        @NotNull
        Boolean enabled
) {}
