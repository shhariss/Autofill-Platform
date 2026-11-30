package com.hhs.autofill_application.autofill.profile.dto;

import com.hhs.autofill_application.autofill.profile.enums.ProfileScope;

import java.time.Instant;
import java.util.Set;

public record ProfileResponse(
        Long id,
        String name,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt,
        ProfileScope scope,
        Set<String> websiteOrigins
) { }
