package com.hhs.autofill_application.autofill.service.dto;

import com.hhs.autofill_application.autofill.enums.FieldControlType;

public record IndexableObservation(
        Long observationId,
        Long autofillDataId,
        Long userId,
        FieldControlType controlType,
        String normalizedText
) { }
