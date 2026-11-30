package com.hhs.autofill_application.autofill.policy.entity;

import com.hhs.autofill_application.autofill.policy.common.PolicyConstants;
import com.hhs.autofill_application.autofill.policy.enums.PolicyOperator;
import com.hhs.autofill_application.autofill.policy.enums.PolicyScope;
import com.hhs.autofill_application.autofill.policy.enums.PolicyTarget;
import com.hhs.autofill_application.user.entity.AppUser;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(
        name = "field_policy_rule",
        indexes = {
                @Index(
                        name = "idx_policy_user_enabled",
                        columnList = "user_id, enabled"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class FieldPolicyRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = PolicyConstants.POLICY_SCOPE_LENGTH)
    private PolicyScope scope;

    // Null for GLOBAL; required for ORIGIN.
    @Column(name = "site_origin", length = PolicyConstants.POLICY_SITE_ORIGIN_MAX)
    private String siteOrigin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = PolicyConstants.POLICY_TARGET_LENGTH)
    private PolicyTarget target;

    @Enumerated(EnumType.STRING)
    @Column(length = PolicyConstants.POLICY_OPERATOR_LENGTH)
    private PolicyOperator operator;

    @Column(name = "match_value", length = PolicyConstants.POLICY_MATCH_VALUE_MAX)
    private String matchValue;

    @Column(nullable = false)
    private boolean enabled = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;
}
