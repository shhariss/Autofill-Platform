package com.hhs.autofill_application.autofill.dto.data;

import jakarta.validation.constraints.NotNull;

public record SetAutofillDataEnabledRequest(
        @NotNull
        Boolean enabled
) { }
