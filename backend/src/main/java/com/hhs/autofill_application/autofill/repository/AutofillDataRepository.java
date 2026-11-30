package com.hhs.autofill_application.autofill.repository;

import com.hhs.autofill_application.autofill.dto.data.AutofillDataResponse;
import com.hhs.autofill_application.autofill.entity.AutofillData;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AutofillDataRepository extends JpaRepository<AutofillData, Long> {
    // Serialize version numbering and global-current updates for this owned field.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT data FROM AutofillData data WHERE data.id = :id AND data.user.id = :userId")
    Optional<AutofillData> findOwnedForVersionUpdate(
            @Param("id") Long id,
            @Param("userId") Long userId
    );

    Optional<AutofillData> findByIdAndUser_Id(Long id, Long userId);

    @Query("""
        SELECT new com.hhs.autofill_application.autofill.dto.data.AutofillDataResponse(
            d.id,
            d.displayName,
            d.category,
            d.enabled,
            v.id,
            d.createdAt,
            d.updatedAt
        )
        FROM AutofillData d
        LEFT JOIN d.currentVersion v
        WHERE d.user.id = :userId
        ORDER BY d.displayName, d.id
        """)
    List<AutofillDataResponse> findOwnedSummaries(
            @Param("userId") Long userId
    );
}
