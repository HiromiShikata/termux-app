package com.termux.app.sessiondefinition;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.regex.Pattern;

/**
 * Decides when the stored session-definition URL must move to the console's current access token.
 *
 * The console answers an HTTPS document fetch with the {@link #CURRENT_ACCESS_TOKEN_HEADER} header while the
 * previous token is still accepted during its migration period. This class replaces the {@code k} query value of
 * the stored URL with that token, and only when the response comes from the same host as the stored URL.
 */
public final class SessionDefinitionAccessTokenRotation {

    public static final String CURRENT_ACCESS_TOKEN_HEADER = "X-Tdpm-Console-Current-Access-Token";

    private static final String ACCESS_TOKEN_QUERY_KEY = "k";

    private static final Pattern URL_UNRESERVED_TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9._~-]+");

    private SessionDefinitionAccessTokenRotation() {
    }

    /**
     * Returns the stored URL with its {@code k} value replaced by {@code currentAccessToken}, or {@code null} when the
     * stored URL must stay as it is. All other query parameters and the fragment are kept as they are.
     */
    public static String rotatedStoredUrl(String storedUrl, String responseUrl, String currentAccessToken) {
        if (isNullOrEmpty(storedUrl) || isNullOrEmpty(responseUrl) || isNullOrEmpty(currentAccessToken)) {
            return null;
        }
        if (!URL_UNRESERVED_TOKEN_PATTERN.matcher(currentAccessToken).matches()) {
            return null;
        }

        URL stored;
        URL response;
        try {
            stored = new URL(storedUrl);
            response = new URL(responseUrl);
        } catch (MalformedURLException malformed) {
            return null;
        }
        if (!"https".equalsIgnoreCase(stored.getProtocol()) || !"https".equalsIgnoreCase(response.getProtocol())) {
            return null;
        }
        if (!stored.getHost().equalsIgnoreCase(response.getHost())) {
            return null;
        }

        int fragmentStart = storedUrl.indexOf('#');
        String fragment = fragmentStart < 0 ? "" : storedUrl.substring(fragmentStart);
        String withoutFragment = fragmentStart < 0 ? storedUrl : storedUrl.substring(0, fragmentStart);
        int queryStart = withoutFragment.indexOf('?');
        if (queryStart < 0) {
            return null;
        }
        String base = withoutFragment.substring(0, queryStart);
        String[] parameters = withoutFragment.substring(queryStart + 1).split("&", -1);

        boolean keyFound = false;
        boolean valueChanged = false;
        for (int index = 0; index < parameters.length; index++) {
            String parameter = parameters[index];
            int equalsIndex = parameter.indexOf('=');
            String name = equalsIndex < 0 ? parameter : parameter.substring(0, equalsIndex);
            if (!ACCESS_TOKEN_QUERY_KEY.equals(name)) {
                continue;
            }
            keyFound = true;
            String storedValue = equalsIndex < 0 ? "" : parameter.substring(equalsIndex + 1);
            if (!storedValue.equals(currentAccessToken)) {
                valueChanged = true;
            }
            parameters[index] = ACCESS_TOKEN_QUERY_KEY + "=" + currentAccessToken;
        }
        if (!keyFound || !valueChanged) {
            return null;
        }
        return base + "?" + String.join("&", parameters) + fragment;
    }

    private static boolean isNullOrEmpty(String value) {
        return value == null || value.isEmpty();
    }
}
