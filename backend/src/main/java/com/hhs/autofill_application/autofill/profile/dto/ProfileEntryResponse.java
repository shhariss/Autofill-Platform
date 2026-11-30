package com.hhs.autofill_application.autofill.profile.dto;

public record ProfileEntryResponse(
        Long id,
        Long autofillDataId,
        Long versionId,
        int versionNumber,
        String defaultValue,
        boolean enabled
) {}
