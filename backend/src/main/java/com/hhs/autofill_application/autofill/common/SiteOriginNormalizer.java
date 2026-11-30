package com.hhs.autofill_application.autofill.common;

import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

@Component
public class SiteOriginNormalizer {
    public String normalize(String rawOrigin) {
        if (rawOrigin == null || rawOrigin.isBlank())
            throw invalidOrigin();

        try {
            URI uri = new URI(rawOrigin.strip());
            String scheme = uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost();
            String path = uri.getRawPath();
            int port = uri.getPort();

            // Only accept HTTP(S) origins, not arbitrary URLs.
            if ((!"http".equals(scheme) && !"https".equals(scheme))
                    || host == null || host.isBlank()
                    || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
                    || (path != null && !path.isEmpty() && !"/".equals(path))
                    || port == 0 || port > 65535
            ) {
                throw invalidOrigin();
            }

            // Explicit default ports are equivalent to omitted ports.
            if (("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443))
                port = -1;

            return new URI(
                    scheme,
                    null,
                    host.toLowerCase(Locale.ROOT),
                    port,
                    null,
                    null,
                    null
            ).toASCIIString();
        } catch (URISyntaxException exception) {
            throw invalidOrigin();
        }
    }

    private InvalidResourceStateException invalidOrigin() {
        return new InvalidResourceStateException("A valid HTTP or HTTPS website origin is required.");
    }
}
