package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Slf4j
@RequiredArgsConstructor
public final class FingerprintWriter {
    private final MessageDigest digest;
    private boolean finished;

    public static FingerprintWriter sha256() {
        try {
            return new FingerprintWriter(MessageDigest.getInstance("SHA-256"));
        } catch (NoSuchAlgorithmException exception) {
            log.error("SHA-256 fingerprint generation is unavailable.", exception);
            throw new InvalidResourceStateException("SHA-256 unavailable.");
        }
    }

    public FingerprintWriter add(String value) {
        ensureNotFinished();

        if (value == null) {
            addLength(-1);
            return this;
        }

        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        addLength(bytes.length);
        digest.update(bytes);

        return this;
    }

    public String finish() {
        ensureNotFinished();

        finished = true;
        return HexFormat.of().formatHex(digest.digest());
    }

    private void addLength(int length) {
        digest.update((byte) (length >>> 24));
        digest.update((byte) (length >>> 16));
        digest.update((byte) (length >>> 8));
        digest.update((byte) length);
    }

    private void ensureNotFinished() {
        if (finished) {
            log.error("Fingerprint writer has already been finalized.");
            throw new InvalidResourceStateException("Invalid writer state.");
        }
    }
}
