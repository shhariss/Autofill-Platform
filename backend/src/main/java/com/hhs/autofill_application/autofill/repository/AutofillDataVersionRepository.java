package com.hhs.autofill_application.autofill.repository;

import com.hhs.autofill_application.autofill.entity.AutofillDataVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AutofillDataVersionRepository extends JpaRepository<AutofillDataVersion, Long> {
    Optional<AutofillDataVersion> findFirstByAutofillData_IdOrderByVersionNumberDesc(Long autofillDataId);

    List<AutofillDataVersion> findByAutofillData_IdOrderByVersionNumberDesc(Long autofillDataId);

    Optional<AutofillDataVersion> findByIdAndAutofillData_Id(Long id, Long autofillDataId);
}
