package com.hhs.autofill_application.autofill.profile.entity;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.autofill.profile.common.ProfileConstants;
import com.hhs.autofill_application.autofill.profile.enums.ProfileScope;
import com.hhs.autofill_application.user.entity.AppUser;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(
        name = "autofill_profile",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_profile_user_normalized_name",
                        columnNames = {"user_id", "normalized_name"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class AutofillProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = ProfileConstants.PROFILE_NAME_MAX)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = ProfileConstants.PROFILE_NAME_MAX)
    private String normalizedName;

    @Column(nullable = false)
    private boolean enabled = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = ProfileConstants.PROFILE_SCOPE_LENGTH
    )
    private ProfileScope scope = ProfileScope.GLOBAL;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "autofill_profile_website",
            joinColumns = {
                    @JoinColumn(name = "profile_id")
            },
            uniqueConstraints = {
                    @UniqueConstraint(
                            name = "uk_profile_website_origin",
                            columnNames = {"profile_id", "website_origin"}
                    )
            }
    )
    @Column(name = "website_origin", nullable = false, length = AutofillLimits.PAGE_ORIGIN_MAX)
    private Set<String> websiteOrigins = new HashSet<>();
}
