package com.termux.app.sessiondefinition;

public final class SessionDefinitionCurrentAccessTokenCapture implements SessionDefinitionCurrentAccessTokenListener {

    private String currentAccessToken;

    @Override
    public synchronized void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken) {
        this.currentAccessToken = currentAccessToken;
    }

    public synchronized String takeCurrentAccessToken() {
        String capturedAccessToken = currentAccessToken;
        currentAccessToken = null;
        return capturedAccessToken;
    }
}
