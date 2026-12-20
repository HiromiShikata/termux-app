package com.termux.app.sessiondefinition;

import org.json.JSONException;

import java.io.IOException;

public final class SessionDefinitionUrlTagAdoption {
    private final SessionDefinitionUrlStore urlStore;
    private final SessionDefinitionLoader loader;

    public SessionDefinitionUrlTagAdoption(SessionDefinitionUrlStore urlStore, SessionDefinitionLoader loader) {
        this.urlStore = urlStore;
        this.loader = loader;
    }

    public SessionDefinitionUrlTagOutcome adopt(String candidateUrl) {
        String storedAtStart = urlStore.getStoredUrl();
        if (storedAtStart == null || storedAtStart.trim().isEmpty()) return SessionDefinitionUrlTagOutcome.REJECTED_NO_STORED_URL;
        if (!SessionDefinitionUrlTagTargetPolicy.acceptsCandidate(storedAtStart, candidateUrl)) {
            return SessionDefinitionUrlTagOutcome.REJECTED_DIFFERENT_ENDPOINT;
        }
        if (storedAtStart.equals(candidateUrl)) return SessionDefinitionUrlTagOutcome.ALREADY_CURRENT;
        try {
            SessionDefinitionLoadResult result = loader.load(candidateUrl);
            if (result.getTotalGroupCount() > 0 && result.getFailedGroupCount() == result.getTotalGroupCount()) {
                return SessionDefinitionUrlTagOutcome.LOAD_FAILED;
            }
        } catch (IOException | JSONException | RuntimeException ignored) {
            return SessionDefinitionUrlTagOutcome.LOAD_FAILED;
        }
        return urlStore.compareAndSetStoredUrl(storedAtStart, candidateUrl)
            ? SessionDefinitionUrlTagOutcome.ADOPTED
            : SessionDefinitionUrlTagOutcome.STORED_URL_CHANGED_DURING_LOAD;
    }
}
