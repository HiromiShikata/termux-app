package com.termux.app.sessiondefinition;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SessionDefinitionUrlTagTargetPolicy {
    private SessionDefinitionUrlTagTargetPolicy() {
    }

    public static boolean acceptsCandidate(String storedUrl, String candidateUrl) {
        if (isBlank(storedUrl) || isBlank(candidateUrl)) return false;
        try {
            URI stored = new URI(storedUrl.trim());
            URI candidate = new URI(candidateUrl.trim());
            if (!"https".equalsIgnoreCase(candidate.getScheme()) || candidate.getUserInfo() != null
                || candidate.getFragment() != null || candidate.getHost() == null
                || stored.getHost() == null || !candidate.getHost().equalsIgnoreCase(stored.getHost())
                || effectivePort(candidate) != effectivePort(stored)
                || !candidate.getPath().equals(stored.getPath())) return false;
            Map<String, List<String>> storedParameters = queryParameters(stored.getRawQuery());
            Map<String, List<String>> candidateParameters = queryParameters(candidate.getRawQuery());
            List<String> candidateTokens = candidateParameters.remove("k");
            if (candidateTokens == null || candidateTokens.size() != 1 || candidateTokens.get(0).isEmpty()) return false;
            storedParameters.remove("k");
            return storedParameters.equals(candidateParameters);
        } catch (URISyntaxException | RuntimeException ignored) {
            return false;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static int effectivePort(URI uri) {
        return uri.getPort() < 0 ? 443 : uri.getPort();
    }

    private static Map<String, List<String>> queryParameters(String rawQuery) {
        Map<String, List<String>> parameters = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) return parameters;
        for (String parameter : rawQuery.split("&", -1)) {
            String[] parts = parameter.split("=", 2);
            String name = parts[0];
            String value = parts.length == 2 ? parts[1] : "";
            parameters.computeIfAbsent(name, ignored -> new ArrayList<>()).add(value);
        }
        for (List<String> values : parameters.values()) Collections.sort(values);
        return parameters;
    }
}
