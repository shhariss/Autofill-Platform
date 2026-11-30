package com.hhs.autofill_application.common.util;

public final class StringNormalizer {
    private StringNormalizer() {}

    public static String normalizeSkillName(String value) {
        if (value == null) return null;

        return value.trim().replaceAll("\\s+", " ");
    }
}
