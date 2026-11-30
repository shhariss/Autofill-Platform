package com.hhs.autofill_application.autofill.dto.data;

import java.time.Instant;

public record AutofillDataResponse(
        Long id,
        String displayName,
        String category,
        boolean enabled,
        Long currentVersionId,
        Instant createdAt,
        Instant updatedAt
) { }
