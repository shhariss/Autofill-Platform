package com.hhs.autofill_application.autofill.dto.resolve;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record FieldOptionRequest(
        @PositiveOrZero
        int position,

        @NotBlank
        @Size(max = AutofillLimits.OPTION_LABEL_MAX)
        String label,

        @Size(max = AutofillLimits.OPTION_VALUE_MAX)
        String submittedValue,

        boolean disabled,
        boolean placeholder
) { }
