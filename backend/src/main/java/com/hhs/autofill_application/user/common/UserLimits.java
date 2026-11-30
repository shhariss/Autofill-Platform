package com.hhs.autofill_application.user.common;

public final class UserLimits {
    private UserLimits() {}

    public static final int MAX_EMAIL_LENGTH = 254;

    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_PASSWORD_LENGTH = 72;
    public static final int MAX_HASHED_PASSWORD_LENGTH = 255;
}
