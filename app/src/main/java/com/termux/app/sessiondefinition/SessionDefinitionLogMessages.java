package com.termux.app.sessiondefinition;

public final class SessionDefinitionLogMessages {

    private SessionDefinitionLogMessages() {
    }

    public static String loadFailed(String baseUrl) {
        return "Failed to load session definition from " + SessionDefinitionUrlRedactor.redactAccessToken(baseUrl);
    }

    public static String entriesLoadFailed(String baseUrl) {
        return "Failed to load session definition entries from " + SessionDefinitionUrlRedactor.redactAccessToken(baseUrl);
    }
}
