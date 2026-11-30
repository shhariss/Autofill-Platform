package com.hhs.autofill_application.autofill.policy.service;

import com.hhs.autofill_application.autofill.policy.dto.PolicyRuleUpsertRequest;
import com.hhs.autofill_application.autofill.policy.enums.PolicyOperator;
import com.hhs.autofill_application.autofill.policy.enums.PolicyPack;
import com.hhs.autofill_application.autofill.policy.enums.PolicyScope;
import com.hhs.autofill_application.autofill.policy.enums.PolicyTarget;

import java.util.List;

import static com.hhs.autofill_application.autofill.policy.enums.PolicyOperator.*;
import static com.hhs.autofill_application.autofill.policy.enums.PolicyTarget.*;

public final class PolicyPackCatalog {
    private PolicyPackCatalog() {}

    public static List<PolicyRuleUpsertRequest> rulesFor(PolicyPack pack) {
        return switch (pack) {
            case PASSWORD -> List.of(
                    global(CONTROL_TYPE, EQUALS, "PASSWORD"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "current-password"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "new-password"),
                    global(LABEL, CONTAINS, "password")
            );

            case PAYMENT_CARD -> List.of(
                    global(AUTOCOMPLETE, HAS_TOKEN, "cc-number"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "cc-name"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "cc-exp"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "cc-exp-month"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "cc-exp-year"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "cc-csc"),
                    global(AUTOCOMPLETE, HAS_TOKEN, "cc-type"),
                    global(LABEL, CONTAINS, "card number"),
                    global(LABEL, CONTAINS, "credit card"),
                    global(LABEL, CONTAINS, "cvv"),
                    global(LABEL, CONTAINS, "cvc")
            );
        };
    }

    private static PolicyRuleUpsertRequest global(PolicyTarget target, PolicyOperator operator, String value) {
        return new PolicyRuleUpsertRequest(
                PolicyScope.GLOBAL,
                null,
                target,
                operator,
                value
        );
    }
}
