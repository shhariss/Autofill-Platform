package com.hhs.autofill_application.autofill.dto.version;

import com.hhs.autofill_application.autofill.enums.FieldControlType;

import java.time.Instant;
import java.util.List;

public record AnswerVersionResponse(
        Long id,
        Long autofillDataId,
        int versionNumber,
        boolean current,
        String defaultValue,
        Instant createdAt,
        List<RepresentationResponse> representations
) {
    public record RepresentationResponse(
            Long id,
            FieldControlType controlType,
            List<String> responseValues,
            boolean editable,
            boolean multiple,
            boolean required,
            List<OptionResponse> options
    ) { }

    public record OptionResponse(
            String label,
            String submittedValue
    ) { }
}
