package com.termux.app.sessiondefinition;

import com.termux.app.outputtag.OutputTagScanner;

import java.util.List;

public final class SessionDefinitionUrlTagScanner {
    public static final String TAG_NAME = "session-definition-url";

    private final OutputTagScanner scanner = new OutputTagScanner(TAG_NAME, value -> {
        String normalized = value.replaceAll("\\s", "");
        return normalized.isEmpty() ? null : normalized;
    });

    public List<String> newUrls(String output) {
        return scanner.newValues(output);
    }
}
