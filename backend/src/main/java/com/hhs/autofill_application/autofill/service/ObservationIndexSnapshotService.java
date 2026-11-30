package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.entity.AutofillData;
import com.hhs.autofill_application.autofill.entity.AutofillDataVersion;
import com.hhs.autofill_application.autofill.entity.FieldObservation;
import com.hhs.autofill_application.autofill.repository.FieldObservationRepository;
import com.hhs.autofill_application.autofill.service.dto.IndexableObservation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ObservationIndexSnapshotService {
    private final FieldObservationRepository observationRepository;

    @Transactional(readOnly = true)
    public Optional<IndexableObservation> loadEligible(Long observationId) {
        Optional<FieldObservation> existing = observationRepository.findById(observationId);

        if (existing.isEmpty()) {
            log.debug("Observation not found with id {}", observationId);
            return Optional.empty();
        }

        FieldObservation observation = existing.get();
        AutofillData data = observation.getAutofillData();

        if (data == null
                || data.getUser() == null
                || !data.isEnabled()
                || observation.getNormalizedText() == null
                || observation.getNormalizedText().isBlank()
        ) {
            log.debug("Observation with id {} is not eligible for indexing", observationId);
            return Optional.empty();
        }

        AutofillDataVersion version = data.getCurrentVersion();

        if (version == null)
            return Optional.empty();

        boolean hasDefault = version.getDefaultValue() != null && !version.getDefaultValue().isBlank();

        boolean hasRepresentation = version.getRepresentations().stream()
                .anyMatch(representation ->
                        representation.getResponseValues() != null && representation.getResponseValues().stream()
                                .anyMatch(value -> value != null && !value.isBlank())
                );

        if (!hasDefault && !hasRepresentation) {
            log.debug("Observation with id {} is not eligible for indexing", observationId);
            return Optional.empty();
        }

        return Optional.of(
                new IndexableObservation(
                        observation.getId(),
                        data.getId(),
                        data.getUser().getId(),
                        observation.getControlType(),
                        observation.getNormalizedText()
                )
        );
    }

    @Transactional(readOnly = true)
    public Optional<IndexableObservation> loadEligible(AutofillContext context, Long observationId) {
        return loadEligible(observationId)
                .filter(snapshot ->
                        context.userId().equals(snapshot.userId()));
    }
}
