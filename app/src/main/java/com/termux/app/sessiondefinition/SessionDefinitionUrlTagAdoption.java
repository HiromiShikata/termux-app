package com.termux.app.sessiondefinition;

import org.json.JSONException;

import java.io.IOException;

public final class SessionDefinitionUrlTagAdoption {
    private final SessionDefinitionUrlStore urlStore;
    private final SessionDefinitionLoader loader;
    private final SessionDefinitionCurrentAccessTokenCapture tokenCapture;
    private final SessionDefinitionAccessTokenSwitchRecorder switchRecorder;

    public SessionDefinitionUrlTagAdoption(SessionDefinitionUrlStore urlStore, SessionDefinitionLoader loader) {
        this(urlStore, loader, null, (oldUrl, newUrl) -> { });
    }

    public SessionDefinitionUrlTagAdoption(SessionDefinitionUrlStore urlStore, SessionDefinitionLoader loader,
                                           SessionDefinitionCurrentAccessTokenCapture tokenCapture,
                                           SessionDefinitionAccessTokenSwitchRecorder switchRecorder) {
        this.urlStore = urlStore;
        this.loader = loader;
        this.tokenCapture = tokenCapture;
        this.switchRecorder = switchRecorder;
    }

    public SessionDefinitionUrlTagOutcome adopt(String candidateUrl) {
        String storedAtStart = urlStore.getStoredUrl();
        if (storedAtStart == null || storedAtStart.trim().isEmpty()) return SessionDefinitionUrlTagOutcome.REJECTED_NO_STORED_URL;
        if (!SessionDefinitionUrlTagTargetPolicy.acceptsCandidate(storedAtStart, candidateUrl)) {
            return SessionDefinitionUrlTagOutcome.REJECTED_DIFFERENT_ENDPOINT;
        }
        if (storedAtStart.equals(candidateUrl)) return SessionDefinitionUrlTagOutcome.ALREADY_CURRENT;
        if (tokenCapture != null) tokenCapture.takeCurrentAccessToken();
        try {
            SessionDefinitionLoadResult result = loader.load(candidateUrl);
            if (result.getTotalGroupCount() > 0 && result.getFailedGroupCount() == result.getTotalGroupCount()) {
                return SessionDefinitionUrlTagOutcome.LOAD_FAILED;
            }
        } catch (IOException | JSONException | RuntimeException ignored) {
            return SessionDefinitionUrlTagOutcome.LOAD_FAILED;
        }
        String currentAccessToken = tokenCapture == null ? null : tokenCapture.takeCurrentAccessToken();
        String finalUrl = SessionDefinitionAccessTokenRotation.rotatedStoredUrl(
            candidateUrl, candidateUrl, currentAccessToken);
        if (finalUrl == null) finalUrl = candidateUrl;
        if (finalUrl.equals(storedAtStart)) return SessionDefinitionUrlTagOutcome.ALREADY_CURRENT;
        if (!urlStore.compareAndSetStoredUrl(storedAtStart, finalUrl)) {
            return SessionDefinitionUrlTagOutcome.STORED_URL_CHANGED_DURING_LOAD;
        }
        if (!finalUrl.equals(candidateUrl)) switchRecorder.record(candidateUrl, finalUrl);
        return SessionDefinitionUrlTagOutcome.ADOPTED;
    }
}
