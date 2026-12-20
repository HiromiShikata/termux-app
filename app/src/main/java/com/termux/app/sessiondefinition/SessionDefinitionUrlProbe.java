package com.termux.app.sessiondefinition;

import org.json.JSONException;

import java.io.IOException;

public final class SessionDefinitionUrlProbe implements SessionDefinitionUrlValidator {

    private final SessionDefinitionDocumentFetcher fetcher;
    private final SessionDefinitionParser parser;

    public SessionDefinitionUrlProbe(SessionDefinitionDocumentFetcher fetcher, SessionDefinitionParser parser) {
        this.fetcher = fetcher;
        this.parser = parser;
    }

    @Override
    public SessionDefinitionUrlProbeResult probe(String url) {
        if (url.trim().isEmpty()) {
            return SessionDefinitionUrlProbeResult.rejected("Empty URL");
        }
        try {
            parser.parseIndex(fetcher.fetch(url), url);
            return SessionDefinitionUrlProbeResult.accepted();
        } catch (SessionDefinitionHttpStatusException exception) {
            return SessionDefinitionUrlProbeResult.rejected("HTTP " + exception.getStatusCode());
        } catch (IOException exception) {
            return SessionDefinitionUrlProbeResult.rejected(
                "Network error: " + exception.getClass().getSimpleName() + ": " + exception.getMessage());
        } catch (JSONException exception) {
            return SessionDefinitionUrlProbeResult.rejected(
                "Invalid session definition: " + exception.getMessage());
        }
    }
}
