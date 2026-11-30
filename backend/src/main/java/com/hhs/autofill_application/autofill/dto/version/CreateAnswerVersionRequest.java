package com.hhs.autofill_application.autofill.dto.version;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import jakarta.validation.constraints.*;

import java.util.List;

public record CreateAnswerVersionRequest(
        @NotNull
        @Positive
        Long sourceRepresentationId,

        @NotEmpty
        @Size(max = AutofillLimits.CURRENT_VALUES_MAX)
        List<@NotBlank @Size(max = AutofillLimits.RESPONSE_VALUE_MAX) String> responseValues,

        boolean makeCurrent
) { }
