package com.hhs.autofill_application.autofill.policy.repository;

import com.hhs.autofill_application.autofill.policy.entity.FieldPolicyRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FieldPolicyRuleRepository extends JpaRepository<FieldPolicyRule, Long> {
    // Used by the /resolve policy evaluator.
    List<FieldPolicyRule> findByUser_IdAndEnabledTrue(Long userId);

    // Management must include disabled rules.
    List<FieldPolicyRule> findByUser_IdOrderByIdAsc(Long userId);

    // Never trust a client-supplied rule ID without checking ownership.
    Optional<FieldPolicyRule> findByIdAndUser_Id(Long id, Long userId);
}
