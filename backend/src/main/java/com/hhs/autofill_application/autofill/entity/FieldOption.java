package com.hhs.autofill_application.autofill.entity;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.common.util.InternalOnly;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "field_option",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_field_option_position",
                        columnNames = {
                                "field_observation_id",
                                "option_position"
                        }
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@InternalOnly
public class FieldOption {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "field_observation_id", nullable = false)
    private FieldObservation fieldObservation;

    @Column(name = "option_position", nullable = false)
    private int position;

    @Column(nullable = false, length = AutofillLimits.OPTION_LABEL_MAX)
    private String label;

    @Column(length = AutofillLimits.OPTION_VALUE_MAX)
    private String submittedValue;

    @Column(nullable = false)
    private boolean disabled;

    @Column(nullable = false)
    private boolean placeholder;
}
