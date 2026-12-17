package com.termux.app.sessiondefinition;

public final class SessionDefinitionStoredUrlRotator implements SessionDefinitionCurrentAccessTokenListener {

    private final SessionDefinitionUrlStore urlStore;

    public SessionDefinitionStoredUrlRotator(SessionDefinitionUrlStore urlStore) {
        this.urlStore = urlStore;
    }

    @Override
    public void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken) {
        String rotatedUrl = SessionDefinitionAccessTokenRotation.rotatedStoredUrl(
            urlStore.getStoredUrl(), responseUrl, currentAccessToken);
        if (rotatedUrl == null) {
            return;
        }
        urlStore.setStoredUrl(rotatedUrl);
    }
}
