package com.hhs.autofill_application.autofill.policy.common;

import com.hhs.autofill_application.autofill.common.AutofillLimits;

public final class PolicyConstants {
    private  PolicyConstants() {}

    public static final int POLICY_SCOPE_LENGTH = 32;
    public static final int POLICY_TARGET_LENGTH = 32;
    public static final int POLICY_OPERATOR_LENGTH = 32;
    public static final int POLICY_MATCH_VALUE_MAX = 1000;
    public static final int POLICY_SITE_ORIGIN_MAX = AutofillLimits.PAGE_ORIGIN_MAX;
}
