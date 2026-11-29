package com.termux.app.sessiondefinition;

public final class SessionDefinitionUrlRedactor {

    private SessionDefinitionUrlRedactor() {
    }

    public static String redactAccessToken(String url) {
        return url.replaceAll("([?&]k=)[^&]*", "$1<redacted>");
    }
}
