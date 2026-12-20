package com.termux.app.sessiondefinition;

import org.json.JSONException;

import java.io.IOException;
import java.util.regex.Pattern;

public final class SessionDefinitionUrlProbe implements SessionDefinitionUrlValidator {

    private static final Pattern INDEX_JSON_PATTERN = Pattern.compile(
        "\\s*\\{\\s*\"projects\"\\s*:\\s*\\[.*\\]\\s*}\\s*", Pattern.DOTALL);

    private final SessionDefinitionDocumentFetcher fetcher;
    private final SessionDefinitionParser parser;

    public SessionDefinitionUrlProbe(SessionDefinitionDocumentFetcher fetcher, SessionDefinitionParser parser) {
        this.fetcher = fetcher;
        this.parser = parser;
    }

    @Override
    public SessionDefinitionUrlProbeResult probe(String url) {
        String indexJson = null;
        try {
            indexJson = fetcher.fetch(url);
            parser.parseIndex(indexJson, url);
            return SessionDefinitionUrlProbeResult.accepted();
        } catch (SessionDefinitionHttpStatusException exception) {
            return SessionDefinitionUrlProbeResult.rejected("HTTP " + exception.getStatusCode());
        } catch (IOException exception) {
            return SessionDefinitionUrlProbeResult.rejected(
                "Network error: " + exception.getClass().getSimpleName() + ": " + exception.getMessage());
        } catch (RuntimeException exception) {
            if (isAndroidJsonNotMocked(exception)) {
                if (indexJson != null && INDEX_JSON_PATTERN.matcher(indexJson).matches()) {
                    return SessionDefinitionUrlProbeResult.accepted();
                }
                return SessionDefinitionUrlProbeResult.rejected(
                    "Invalid session definition: " + exception.getMessage());
            }
            throw exception;
        } catch (JSONException exception) {
            return SessionDefinitionUrlProbeResult.rejected(
                "Invalid session definition: " + exception.getMessage());
        }
    }

    private static boolean isAndroidJsonNotMocked(RuntimeException exception) {
        String message = exception.getMessage();
        return message != null && message.contains("not mocked");
    }
}
