package com.hhs.autofill_application.security.dto;

import com.hhs.autofill_application.common.util.InternalOnly;

@InternalOnly
public record IssuedAccessToken(
        String value,
        long expiresInSeconds
) { }
