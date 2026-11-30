package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.dto.resolve.FieldObservationRequest;
import com.hhs.autofill_application.autofill.dto.resolve.FieldOptionRequest;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FieldFingerprintService {
    private final FieldNormalizer fieldNormalizer;

    public String fingerprint(FieldObservationRequest field) {
        FingerprintWriter writer = FingerprintWriter.sha256();

        writer.add(fieldNormalizer.normalizeText(field.pageOrigin()));
        writer.add(field.fieldName());
        writer.add(field.htmlId());
        writer.add(fieldNormalizer.normalizeText(field.inputType()));
        writer.add(fieldNormalizer.normalizeText(field.autocomplete()));
        writer.add(field.controlType() == null ? null : field.controlType().name());
        writer.add(fieldNormalizer.normalizeText(field.label()));
        writer.add(fieldNormalizer.normalizeText(field.ariaLabel()));
        writer.add(fieldNormalizer.normalizeText(field.placeholder()));
        writer.add(fieldNormalizer.normalizeText(field.fieldContext()));
        writer.add(Boolean.toString(field.required()));
        writer.add(Boolean.toString(field.multiple()));
        writer.add(Boolean.toString(field.readOnly()));
        writer.add(field.min());
        writer.add(field.max());
        writer.add(field.step());
        writer.add(field.pattern());

        List<FieldOptionRequest> options = sortedOptions(field.options());

        writer.add(Integer.toString(options.size()));

        for (FieldOptionRequest option : options) {
            writer.add(Integer.toString(option.position()));
            writer.add(fieldNormalizer.normalizeText(option.label()));
            writer.add(option.submittedValue());
            writer.add(Boolean.toString(option.placeholder()));
        }

        return writer.finish();
    }

    public String optionSetFingerprint(List<FieldOptionRequest> options) {
        if (options == null || options.isEmpty())
            return null;

        FingerprintWriter writer = FingerprintWriter.sha256();
        List<FieldOptionRequest> sortedOptions = sortedOptions(options);

        writer.add(Integer.toString(sortedOptions.size()));

        for (FieldOptionRequest option : sortedOptions) {
            writer.add(Integer.toString(option.position()));
            writer.add(fieldNormalizer.normalizeText(option.label()));
            writer.add(option.submittedValue());
            writer.add(Boolean.toString(option.placeholder()));
        }

        return writer.finish();
    }

    private List<FieldOptionRequest> sortedOptions(List<FieldOptionRequest> options) {
        if (options == null || options.isEmpty())
            return new ArrayList<>();

        List<FieldOptionRequest> sorted = new ArrayList<>(options);

        sorted.sort(
                Comparator.comparingInt(FieldOptionRequest::position)
                        .thenComparing(
                                option -> fieldNormalizer.normalizeText(option.label()),
                                Comparator.nullsFirst(Comparator.naturalOrder())
                        )
                        .thenComparing(
                                FieldOptionRequest::submittedValue,
                                Comparator.nullsFirst(Comparator.naturalOrder())
                        )
        );

        return sorted;
    }

    public String scopedFingerprint(Long userId, String observationFingerprint) {
        if (userId == null || observationFingerprint == null) {
            log.error("UserId or observationFingerprint is null");
            throw new InvalidResourceStateException("User ID and observation fingerprint are required.");
        }

        return FingerprintWriter.sha256()
                .add(userId.toString())
                .add(observationFingerprint)
                .finish();
    }
}
