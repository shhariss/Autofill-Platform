package com.hhs.autofill_application.autofill.policy.enums;

import com.hhs.autofill_application.autofill.policy.common.PolicyConstants;

/// LENGTH: {@link PolicyConstants#POLICY_SCOPE_LENGTH}
public enum PolicyScope {
    // Rule applies everywhere
    GLOBAL,

    // Rule applies to one exact website origin
    ORIGIN
}
