package com.hhs.autofill_application.autofill.policy.service;

import com.hhs.autofill_application.autofill.common.SiteOriginNormalizer;
import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.enums.FieldControlType;
import com.hhs.autofill_application.autofill.policy.common.PolicyConstants;
import com.hhs.autofill_application.autofill.policy.dto.PolicyRuleResponse;
import com.hhs.autofill_application.autofill.policy.dto.PolicyRuleUpsertRequest;
import com.hhs.autofill_application.autofill.policy.entity.FieldPolicyRule;
import com.hhs.autofill_application.autofill.policy.enums.PolicyOperator;
import com.hhs.autofill_application.autofill.policy.enums.PolicyPack;
import com.hhs.autofill_application.autofill.policy.enums.PolicyScope;
import com.hhs.autofill_application.autofill.policy.enums.PolicyTarget;
import com.hhs.autofill_application.autofill.policy.repository.FieldPolicyRuleRepository;
import com.hhs.autofill_application.autofill.service.FieldNormalizer;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import com.hhs.autofill_application.common.exception.ResourceNotFoundException;
import com.hhs.autofill_application.user.entity.AppUser;
import com.hhs.autofill_application.user.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FieldPolicyManagementService {
    private final FieldPolicyRuleRepository ruleRepository;
    private final AppUserRepository userRepository;
    private final SiteOriginNormalizer originNormalizer;
    private final FieldNormalizer fieldNormalizer;

    @Transactional(readOnly = true)
    public List<PolicyRuleResponse> list(AutofillContext context) {
        return ruleRepository.findByUser_IdOrderByIdAsc(context.userId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PolicyRuleResponse get(AutofillContext context, Long id) {
        return toResponse(findOwned(context, id));
    }

    @Transactional
    public PolicyRuleResponse create(AutofillContext context, PolicyRuleUpsertRequest request) {
        FieldPolicyRule rule = new FieldPolicyRule();

        // Ownership comes from authentication, never from the request.
        rule.setUser(userRepository.getReferenceById(context.userId()));
        rule.setEnabled(true);

        applyConfiguration(rule, request);

        return toResponse(ruleRepository.saveAndFlush(rule));
    }

    @Transactional
    public PolicyRuleResponse update(AutofillContext context, Long id, PolicyRuleUpsertRequest request) {
        FieldPolicyRule rule = findOwned(context, id);

        // Preserve its enabled state when replacing its configuration.
        applyConfiguration(rule, request);

        return toResponse(ruleRepository.saveAndFlush(rule));
    }

    @Transactional
    public PolicyRuleResponse setEnabled(AutofillContext context, Long id, boolean enabled) {
        FieldPolicyRule rule = findOwned(context, id);

        rule.setEnabled(enabled);

        return toResponse(ruleRepository.saveAndFlush(rule));
    }

    @Transactional
    public void delete(AutofillContext context, Long id) {
        ruleRepository.delete(findOwned(context, id));
    }

    private FieldPolicyRule findOwned(AutofillContext context, Long id) {
        return ruleRepository.findByIdAndUser_Id(id, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Policy rule", id));
    }

    private void applyConfiguration(FieldPolicyRule rule, PolicyRuleUpsertRequest request) {
        if (request.scope() == null || request.target() == null)
            throw invalidRule();

        rule.setScope(request.scope());
        rule.setTarget(request.target());

        // GLOBAL has no website origin. ORIGIN requires a canonical origin.
        if (request.scope() == PolicyScope.GLOBAL) {
            if (request.siteOrigin() != null)
                throw invalidRule();

            rule.setSiteOrigin(null);
        } else {
            String origin = originNormalizer.normalize(request.siteOrigin());

            // Canonicalization may change string length.
            if (origin.length() > PolicyConstants.POLICY_SITE_ORIGIN_MAX)
                throw invalidRule();

            rule.setSiteOrigin(origin);
        }

        // ANY_FIELD matches without a comparison operator or value.
        if (request.target() == PolicyTarget.ANY_FIELD) {
            if (request.operator() != null || request.matchValue() != null)
                throw invalidRule();

            rule.setOperator(null);
            rule.setMatchValue(null);

            return;
        }

        if (request.operator() == null
                || request.matchValue() == null
                || fieldNormalizer.normalizeText(request.matchValue()) == null
        ) {
            throw invalidRule();
        }

        if (request.target() == PolicyTarget.CONTROL_TYPE && request.operator() != PolicyOperator.EQUALS)
            throw invalidRule();

        if (request.target() != PolicyTarget.AUTOCOMPLETE && request.operator() == PolicyOperator.HAS_TOKEN)
            throw invalidRule();

        String value = request.matchValue().strip();

        if (request.target() == PolicyTarget.CONTROL_TYPE) {
            try {
                value = FieldControlType.valueOf(value.toUpperCase(Locale.ROOT)).name();
            } catch (IllegalArgumentException exception) {
                throw new InvalidResourceStateException("Unsupported field control type.");
            }
        }

        if (value.length() > PolicyConstants.POLICY_MATCH_VALUE_MAX)
            throw invalidRule();

        rule.setOperator(request.operator());
        rule.setMatchValue(value);
    }

    private InvalidResourceStateException invalidRule() {
        return new InvalidResourceStateException("Invalid policy rule configuration.");
    }

    private PolicyRuleResponse toResponse(FieldPolicyRule rule) {
        return new PolicyRuleResponse(
                rule.getId(),
                rule.getScope(),
                rule.getSiteOrigin(),
                rule.getTarget(),
                rule.getOperator(),
                rule.getMatchValue(),
                rule.isEnabled(),
                rule.getCreatedAt(),
                rule.getUpdatedAt()
        );
    }

    @Transactional
    public List<PolicyRuleResponse> installPack(AutofillContext context, PolicyPack pack) {
        // Serialize pack installations for this user.
        AppUser user = userRepository.findLockedForPolicyPackInstall(context.userId())
                .orElseThrow(() -> new InvalidResourceStateException("User account unavailable."));

        Set<PolicyRuleKey> existingKeys = ruleRepository
                .findByUser_IdOrderByIdAsc(context.userId())
                .stream()
                .map(this::ruleKey)
                .collect(Collectors.toCollection(HashSet::new));

        List<FieldPolicyRule> newRules = new ArrayList<>();

        for (PolicyRuleUpsertRequest template : PolicyPackCatalog.rulesFor(pack)) {
            FieldPolicyRule rule = new FieldPolicyRule();

            rule.setUser(user);
            rule.setEnabled(true);

            // Reuse the same validation as manually created rules.
            applyConfiguration(rule, template);

            // A disabled existing rule is still considered installed.
            // Reinstalling a pack must not silently re-enable it.
            if (existingKeys.add(ruleKey(rule)))
                newRules.add(rule);
        }

        if (!newRules.isEmpty()) {
            ruleRepository.saveAll(newRules);
            ruleRepository.flush();
        }

        return newRules.stream()
                .map(this::toResponse)
                .toList();
    }

    private PolicyRuleKey ruleKey(FieldPolicyRule rule) {
        return new PolicyRuleKey(
                rule.getScope(),
                rule.getSiteOrigin(),
                rule.getTarget(),
                rule.getOperator(),
                rule.getMatchValue()
        );
    }

    // Used only to identify equivalent stored rule configurations.
    private record PolicyRuleKey(
            PolicyScope scope,
            String siteOrigin,
            PolicyTarget target,
            PolicyOperator operator,
            String matchValue
    ) { }
}
