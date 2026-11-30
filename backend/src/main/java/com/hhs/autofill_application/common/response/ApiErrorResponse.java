package com.hhs.autofill_application.common.response;

import java.time.LocalDateTime;

// Generic T used for concerns of Object type being susceptible to vulnerabilities
// I think, just being safe
public record ApiErrorResponse<T> (
        LocalDateTime timestamp,
        int status,
        String error,
        T message,
        String path
) { }
