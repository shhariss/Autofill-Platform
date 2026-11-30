package com.hhs.autofill_application.security.common;

import java.time.Duration;

public final class SecurityConstants {
    private SecurityConstants() {}

    public static final int ACCESS_TOKEN_HASH_LENGTH = 64;

    public static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);

    public static final int AUTH_SESSION_ID_LENGTH = 36;

    public static final int REFRESH_TOKEN_HASH_LENGTH = 64;

    public static final Duration AUTH_SESSION_LIFETIME = Duration.ofDays(30);

    public static final int REFRESH_REQUEST_TOKEN_MAX_SIZE = 256;
}
