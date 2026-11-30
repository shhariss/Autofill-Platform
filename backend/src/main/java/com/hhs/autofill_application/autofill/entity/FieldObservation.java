package com.hhs.autofill_application.autofill.entity;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.autofill.enums.FieldControlType;
import com.hhs.autofill_application.common.util.InternalOnly;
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
@Table(
        name = "field_observation",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_field_observation_scoped_fingerprint",
                        columnNames = "scoped_fingerprint"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@InternalOnly
public class FieldObservation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autofill_data_id", nullable = false)
    private AutofillData autofillData;

    @Column(nullable = false, length = AutofillLimits.PAGE_ORIGIN_MAX)
    private String pageOrigin;

    @Column(length = AutofillLimits.PAGE_TITLE_MAX)
    private String pageTitle;

    @Column(columnDefinition = "TEXT")
    private String fieldContext;

    @Column(length = AutofillLimits.FIELD_LABEL_MAX)
    private String label;

    @Column(length = AutofillLimits.FIELD_LABEL_MAX)
    private String ariaLabel;

    @Column(length = AutofillLimits.PLACEHOLDER_MAX)
    private String placeholder;

    @Column(length = AutofillLimits.FIELD_NAME_MAX)
    private String fieldName;

    @Column(length = AutofillLimits.HTML_ID_MAX)
    private String htmlId;

    @Column(length = AutofillLimits.INPUT_TYPE_MAX)
    private String inputType;

    @Column(length = AutofillLimits.AUTOCOMPLETE_MAX)
    private String autocomplete;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = AutofillLimits.FIELD_CONTROL_TYPE_MAX)
    private FieldControlType controlType;

    @Column(nullable = false)
    private boolean required;

    @Column(nullable = false)
    private boolean multiple;

    @Column(nullable = false)
    private boolean readOnly;

    @Column(nullable = false)
    private boolean disabled;

    @Column(length = AutofillLimits.CONSTRAINT_VALUE_MAX)
    private String min;

    @Column(length = AutofillLimits.CONSTRAINT_VALUE_MAX)
    private String max;

    @Column(length = AutofillLimits.CONSTRAINT_VALUE_MAX)
    private String step;

    @Column(columnDefinition = "TEXT")
    private String pattern;

    @Column(columnDefinition = "TEXT")
    private String normalizedText;

    @Column(nullable = false, length = AutofillLimits.FINGERPRINT_LENGTH)
    private String observationFingerprint;

    @Column(name = "scoped_fingerprint", nullable = false, length = AutofillLimits.FINGERPRINT_LENGTH)
    private String scopedFingerprint;

    @OneToMany(mappedBy = "fieldObservation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("position ASC")
    private List<FieldOption> options = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    private Instant createdAt;

    @Column(nullable = false)
    @UpdateTimestamp
    private Instant updatedAt;

    @Column(nullable = false)
    private Instant lastSeenAt;

    @Column(nullable = false)
    private long seenCount = 1;
}
