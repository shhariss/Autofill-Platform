package com.hhs.autofill_application.autofill.profile.repository;

import com.hhs.autofill_application.autofill.profile.dto.ProfileAnswerSelection;
import com.hhs.autofill_application.autofill.profile.entity.AutofillProfileEntry;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AutofillProfileEntryRepository extends JpaRepository<AutofillProfileEntry, Long> {
    @EntityGraph(attributePaths = {"autofillData", "version"})
    List<AutofillProfileEntry> findByProfile_IdOrderByAutofillData_IdAsc(Long profileId);

    Optional<AutofillProfileEntry> findByProfile_IdAndAutofillData_Id(Long profileId, Long autofillDataId);

    @Query("""
        SELECT new com.hhs.autofill_application.autofill.profile.dto.ProfileAnswerSelection(
                e.autofillData.id,
                e.version.id,
                e.enabled
        )
        FROM AutofillProfileEntry e
        WHERE e.profile.id = :profileId AND e.profile.user.id = :userId
        """)
    List<ProfileAnswerSelection> findAnswerSelections(
            @Param("profileId") Long profileId,
            @Param("userId") Long userId
    );
}
