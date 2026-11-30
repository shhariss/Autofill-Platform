package com.hhs.autofill_application.autofill.dto.data;

import com.hhs.autofill_application.autofill.enums.FieldControlType;

import java.util.List;

public record RepresentationResponse(
        Long id,
        FieldControlType controlType,
        String optionSetFingerprint,
        List<String> responseValues
) { }
