package com.hhs.autofill_application.autofill.policy.dto;

import com.hhs.autofill_application.autofill.policy.enums.PolicyOperator;
import com.hhs.autofill_application.autofill.policy.enums.PolicyScope;
import com.hhs.autofill_application.autofill.policy.enums.PolicyTarget;

import java.time.Instant;

public record PolicyRuleResponse(
        Long id,
        PolicyScope scope,
        String siteOrigin,
        PolicyTarget target,
        PolicyOperator operator,
        String matchValue,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) { }
