package com.hhs.autofill_application.autofill.entity;

import com.hhs.autofill_application.common.util.InternalOnly;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "autofill_data_version",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_autofill_data_version_number",
                        columnNames = {"autofill_data_id", "version_number"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@InternalOnly
public class AutofillDataVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autofill_data_id", nullable = false, updatable = false)
    private AutofillData autofillData;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    // A display/default hint; valid autofill still requires a safe representation.
    @Column(columnDefinition = "TEXT", updatable = false)
    private String defaultValue;

    @OneToMany(mappedBy = "version", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<AutofillDataRepresentation> representations = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
