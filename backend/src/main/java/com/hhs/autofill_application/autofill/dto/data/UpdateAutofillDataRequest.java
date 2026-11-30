package com.hhs.autofill_application.autofill.dto.data;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import jakarta.validation.constraints.Size;

public record UpdateAutofillDataRequest(
        @Size(max = AutofillLimits.DISPLAY_NAME_MAX)
        String displayName,

        @Size(max = AutofillLimits.DEFAULT_VALUE_MAX)
        String defaultValue,

        @Size(max = AutofillLimits.CATEGORY_MAX)
        String category,

        Boolean enabled
) { }
