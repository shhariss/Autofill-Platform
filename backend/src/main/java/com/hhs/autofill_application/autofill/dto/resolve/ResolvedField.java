package com.hhs.autofill_application.autofill.dto.resolve;

import com.hhs.autofill_application.autofill.enums.ResolveStatus;

import java.util.List;

public record ResolvedField(
        String clientFieldId,
        ResolveStatus status,
        Long autofillDataId,
        Long representationId,
        String displayName,
        List<String> responseValues
) { }
