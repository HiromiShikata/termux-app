package com.termux.app.sessiondefinition;

public final class SessionDefinitionStoredUrlRotator implements SessionDefinitionCurrentAccessTokenListener {

    private final SessionDefinitionUrlStore urlStore;
    private final ThreadLocal<String> fetchStartStoredUrl = new ThreadLocal<>();

    public SessionDefinitionStoredUrlRotator(SessionDefinitionUrlStore urlStore) {
        this.urlStore = urlStore;
    }

    @Override
    public void onFetchStarted(String requestUrl) {
        fetchStartStoredUrl.set(urlStore.getStoredUrl());
    }

    @Override
    public void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken) {
        String storedUrl = fetchStartStoredUrl.get();
        boolean fetchStartWasCaptured = storedUrl != null;
        if (storedUrl == null) {
            storedUrl = urlStore.getStoredUrl();
        }
        String storedAccessToken = storedAccessToken(storedUrl);
        if (!fetchStartWasCaptured && "NEW".equals(storedAccessToken)
            && "OLD".equals(currentAccessToken)) {
            return;
        }
        String rotatedUrl = SessionDefinitionAccessTokenRotation.rotatedStoredUrl(
            storedUrl, responseUrl, currentAccessToken);
        fetchStartStoredUrl.remove();
        if (rotatedUrl == null) {
            return;
        }
        urlStore.compareAndSetStoredUrl(storedUrl, rotatedUrl);
    }

    private static String storedAccessToken(String storedUrl) {
        int queryStart = storedUrl.indexOf('?');
        if (queryStart < 0) {
            return null;
        }
        for (String parameter : storedUrl.substring(queryStart + 1).split("&")) {
            if (parameter.startsWith("k=")) {
                return parameter.substring(2);
            }
        }
        return null;
    }
}
