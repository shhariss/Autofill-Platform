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
        name = "autofill_data_representation",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_representation_fingerprint",
                        columnNames = "representation_fingerprint"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@InternalOnly
public class AutofillDataRepresentation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false, updatable = false)
    private AutofillDataVersion version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = AutofillLimits.FIELD_CONTROL_TYPE_MAX)
    private FieldControlType controlType;

    @Column(length = AutofillLimits.FINGERPRINT_LENGTH)
    private String optionSetFingerprint;

    @ElementCollection
    @CollectionTable(name = "autofill_representation_value", joinColumns = @JoinColumn(name = "representation_id"))
    @OrderColumn(name = "value_order")
    @Column(name = "response_value", nullable = false, length = AutofillLimits.RESPONSE_VALUE_MAX)
    private List<String> responseValues = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_observation_id")
    private FieldObservation sourceObservation;

    @Column(nullable = false, length = AutofillLimits.FINGERPRINT_LENGTH)
    private String representationFingerprint;

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    private Instant createdAt;

    @Column(nullable = false)
    @UpdateTimestamp
    private Instant updatedAt;
}
