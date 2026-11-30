package com.hhs.autofill_application.autofill.policy.common;

import com.hhs.autofill_application.autofill.policy.enums.PolicyOperator;
import com.hhs.autofill_application.autofill.policy.enums.PolicyScope;
import com.hhs.autofill_application.autofill.policy.enums.PolicyTarget;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

// Introduced because I'm lazy
@Component
public class PolicyEnumLengthValidator {
    @PostConstruct
    public void validate() {
        checkLength(PolicyScope.values(), PolicyConstants.POLICY_SCOPE_LENGTH);
        checkLength(PolicyTarget.values(), PolicyConstants.POLICY_TARGET_LENGTH);
        checkLength(PolicyOperator.values(), PolicyConstants.POLICY_OPERATOR_LENGTH);
    }

    private void checkLength(Enum<?>[] values, int maxLength) {
        for (Enum<?> value : values)
            if (value.name().length() > maxLength)
                throw new IllegalStateException(
                        "Enum %s.%s exceeds database length %d."
                                .formatted(
                                        value.getDeclaringClass().getSimpleName(),
                                        value.name(),
                                        maxLength
                                )
                );
    }
}
