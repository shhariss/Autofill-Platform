package com.hhs.autofill_application.security.Service;

import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Slf4j
@Component
public class OpaqueTokenCodec {
    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        // 32 random bytes provide 256 bits of entropy.
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);

        // URL-safe Base64 produces a printable bearer token.
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException exception) {
            // SHA-256 is required by the Java platform.
            log.debug("SHA-256 is unavailable.", exception);

            throw new InvalidResourceStateException("OTC unavailable");
        }
    }
}
