package com.hhs.autofill_application.autofill.repository;

import com.hhs.autofill_application.autofill.entity.AutofillDataRepresentation;
import com.hhs.autofill_application.autofill.enums.FieldControlType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AutofillDataRepresentationRepository extends JpaRepository<AutofillDataRepresentation, Long> {
    List<AutofillDataRepresentation> findByVersion_IdAndControlType(Long versionId, FieldControlType controlType);

    Optional<AutofillDataRepresentation> findByRepresentationFingerprint(String representationFingerprint);

    // Source must belong to the authenticated user and the requested logical field.
    Optional<AutofillDataRepresentation> findByIdAndVersion_AutofillData_IdAndVersion_AutofillData_User_Id(
            Long id, Long autofillDataId, Long userId
    );
}
