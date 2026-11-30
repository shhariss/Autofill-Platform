package com.hhs.autofill_application.autofill.profile.entity;

import com.hhs.autofill_application.autofill.entity.AutofillData;
import com.hhs.autofill_application.autofill.entity.AutofillDataVersion;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(
        name = "autofill_profile_entry",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_profile_entry_data",
                        columnNames = {"profile_id", "autofill_data_id"}
                )
        }
)
@Getter
@Setter
public class AutofillProfileEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false, updatable = false)
    private AutofillProfile profile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autofill_data_id", nullable = false, updatable = false)
    private AutofillData autofillData;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private AutofillDataVersion version;

    @Column(nullable = false)
    private boolean enabled = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;
}
