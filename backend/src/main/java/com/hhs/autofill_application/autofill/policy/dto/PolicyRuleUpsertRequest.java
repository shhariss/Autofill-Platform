package com.hhs.autofill_application.autofill.policy.dto;

import com.hhs.autofill_application.autofill.policy.common.PolicyConstants;
import com.hhs.autofill_application.autofill.policy.enums.PolicyOperator;
import com.hhs.autofill_application.autofill.policy.enums.PolicyScope;
import com.hhs.autofill_application.autofill.policy.enums.PolicyTarget;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PolicyRuleUpsertRequest(
        @NotNull
        PolicyScope scope,

        @Size(max = PolicyConstants.POLICY_SITE_ORIGIN_MAX)
        String siteOrigin,

        @NotNull
        PolicyTarget target,

        PolicyOperator operator,

        @Size(max = PolicyConstants.POLICY_MATCH_VALUE_MAX)
        String matchValue
) { }
