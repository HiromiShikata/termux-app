package com.termux.app.sessiondefinition;

public final class SessionDefinitionStoredUrlRotator implements SessionDefinitionCurrentAccessTokenListener {

    private final SessionDefinitionUrlStore urlStore;

    public SessionDefinitionStoredUrlRotator(SessionDefinitionUrlStore urlStore) {
        this.urlStore = urlStore;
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
        urlStore.compareAndSetStoredUrl(storedUrl, rotatedUrl);
    }
}
