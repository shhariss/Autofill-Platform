package com.hhs.autofill_application.autofill.policy.service;

import com.hhs.autofill_application.autofill.common.SiteOriginNormalizer;
import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.resolve.FieldObservationRequest;
import com.hhs.autofill_application.autofill.policy.entity.FieldPolicyRule;
import com.hhs.autofill_application.autofill.policy.enums.PolicyTarget;
import com.hhs.autofill_application.autofill.policy.repository.FieldPolicyRuleRepository;
import com.hhs.autofill_application.autofill.service.FieldNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FieldPolicyService {
    private final FieldPolicyRuleRepository ruleRepository;
    private final FieldNormalizer fieldNormalizer;
    private final SiteOriginNormalizer originNormalizer;

    @Transactional(readOnly = true)
    public List<FieldPolicyRule> loadEnabledRules(AutofillContext context) {
        return ruleRepository.findByUser_IdAndEnabledTrue(context.userId());
    }

    public boolean isBlocked(List<FieldPolicyRule> rules, FieldObservationRequest field) {
        // Validate even when the user has no configured rules.
        String origin = originNormalizer.normalize(field.pageOrigin());

        for (FieldPolicyRule rule : rules)
            if (appliesToWebsite(rule, origin) && matches(rule, field))
                return true;

        return false;
    }

    private boolean appliesToWebsite(FieldPolicyRule rule, String normalizedOrigin) {
        return switch (rule.getScope()) {
            case GLOBAL -> true;

            // Stored origins must be canonicalized during rule creation.
            case ORIGIN -> Objects.equals(rule.getSiteOrigin(), normalizedOrigin);
        };
    }

    private boolean matches(FieldPolicyRule rule, FieldObservationRequest field) {
        String fieldValue = "";

        switch (rule.getTarget()) {
            case ANY_FIELD      -> { return true; }
            case CONTROL_TYPE   -> fieldValue = field.controlType() == null ? null : field.controlType().name();
            case LABEL          -> fieldValue = field.label();
            case ARIA_LABEL     -> fieldValue = field.ariaLabel();
            case PLACEHOLDER    -> fieldValue = field.placeholder();
            case FIELD_NAME     -> fieldValue = field.fieldName();
            case AUTOCOMPLETE   -> fieldValue = field.autocomplete();
        }

        String actual = fieldNormalizer.normalizeText(fieldValue);
        String expected = fieldNormalizer.normalizeText(rule.getMatchValue());

        if (actual == null || expected == null || rule.getOperator() == null)
            return false;


        return switch (rule.getOperator()) {
            case EQUALS     -> actual.equals(expected);
            case CONTAINS   -> actual.contains(expected);

            // Autocomplete is a space-separated list of HTML tokens.
            case HAS_TOKEN  ->
                    rule.getTarget() == PolicyTarget.AUTOCOMPLETE
                            && Arrays.asList(actual.split("\\s+")).contains(expected);
        };
    }
}
