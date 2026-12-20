package com.termux.app.sessiondefinition;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class SessionDefinitionUrlTagToken {
    private SessionDefinitionUrlTagToken() {
    }

    public static String sha256Prefix(String url) {
        try {
            URI parsed = new URI(url);
            String query = parsed.getRawQuery();
            if (query == null) return "";
            for (String parameter : query.split("&", -1)) {
                String[] parts = parameter.split("=", 2);
                if ("k".equals(parts[0]) && parts.length == 2 && !parts[1].isEmpty()) {
                    byte[] digest = MessageDigest.getInstance("SHA-256")
                        .digest(parts[1].getBytes(StandardCharsets.UTF_8));
                    StringBuilder result = new StringBuilder(8);
                    for (int index = 0; index < 4; index++) {
                        result.append(String.format("%02x", digest[index]));
                    }
                    return result.toString();
                }
            }
        } catch (URISyntaxException | NoSuchAlgorithmException | RuntimeException ignored) {
        }
        return "";
    }
}
