package com.hhs.autofill_application.autofill.entity;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.common.util.InternalOnly;
import com.hhs.autofill_application.user.entity.AppUser;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "autofill_data")
@Getter
@Setter
@NoArgsConstructor
@InternalOnly
public class AutofillData {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = AutofillLimits.DISPLAY_NAME_MAX)
    private String displayName;

    @Column(length = AutofillLimits.CATEGORY_MAX)
    private String category;

    @Column(nullable = false)
    private boolean enabled = true;

    // Global answer selection. Profiles will be able to override this later.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_version_id")
    private AutofillDataVersion currentVersion;

    @OneToMany(mappedBy = "autofillData", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("versionNumber ASC")
    private List<AutofillDataVersion> versions = new ArrayList<>();

    @OneToMany(mappedBy = "autofillData", fetch = FetchType.LAZY)
    private List<FieldObservation> observations = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    private Instant createdAt;

    @Column(nullable = false)
    @UpdateTimestamp
    private Instant updatedAt;
}
