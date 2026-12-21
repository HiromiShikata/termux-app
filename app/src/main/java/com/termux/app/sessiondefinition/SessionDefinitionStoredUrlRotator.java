package com.termux.app.sessiondefinition;

public final class SessionDefinitionStoredUrlRotator implements SessionDefinitionCurrentAccessTokenListener {

    private final SessionDefinitionUrlStore urlStore;
    private final SessionDefinitionAccessTokenSwitchRecorder switchRecorder;

    public SessionDefinitionStoredUrlRotator(SessionDefinitionUrlStore urlStore) {
        this(urlStore, (oldUrl, newUrl) -> { });
    }

    public SessionDefinitionStoredUrlRotator(SessionDefinitionUrlStore urlStore,
                                             SessionDefinitionAccessTokenSwitchRecorder switchRecorder) {
        this.urlStore = urlStore;
        this.switchRecorder = switchRecorder;
    }

    @Override
    public String onFetchStarted(String requestUrl) {
        return urlStore.getStoredUrl();
    }

    @Override
    public void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken) {
        rotateStoredUrl(responseUrl, currentAccessToken, urlStore.getStoredUrl());
    }

    @Override
    public void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken,
                                             String fetchStartStoredUrl) {
        rotateStoredUrl(responseUrl, currentAccessToken,
            fetchStartStoredUrl == null ? urlStore.getStoredUrl() : fetchStartStoredUrl);
    }

    private void rotateStoredUrl(String responseUrl, String currentAccessToken, String storedUrl) {
        String rotatedUrl = SessionDefinitionAccessTokenRotation.rotatedStoredUrl(
            storedUrl, responseUrl, currentAccessToken);
        if (rotatedUrl == null) {
            return;
        }
        if (urlStore.compareAndSetStoredUrl(storedUrl, rotatedUrl)) {
            switchRecorder.record(storedUrl, rotatedUrl);
        }
    }
}
