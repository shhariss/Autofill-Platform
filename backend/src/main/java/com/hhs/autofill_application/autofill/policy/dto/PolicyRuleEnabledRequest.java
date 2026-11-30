package com.hhs.autofill_application.autofill.policy.dto;

import jakarta.validation.constraints.NotNull;

public record PolicyRuleEnabledRequest(
        @NotNull
        Boolean enabled
) { }
