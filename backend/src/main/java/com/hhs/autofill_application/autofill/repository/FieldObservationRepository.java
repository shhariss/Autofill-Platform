package com.hhs.autofill_application.autofill.repository;

import com.hhs.autofill_application.autofill.entity.FieldObservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FieldObservationRepository extends JpaRepository<FieldObservation, Long> {
    Optional<FieldObservation> findByScopedFingerprint(String scopedFingerprint);

    List<FieldObservation> findByAutofillData_Id(Long autofillDataId);
}
