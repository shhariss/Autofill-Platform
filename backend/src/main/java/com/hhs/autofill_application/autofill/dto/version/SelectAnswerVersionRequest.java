package com.hhs.autofill_application.autofill.dto.version;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SelectAnswerVersionRequest(
        @NotNull
        @Positive
        Long versionId
) { }
