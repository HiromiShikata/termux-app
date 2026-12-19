package com.termux.app.sessiondefinition;

public interface SessionDefinitionCurrentAccessTokenListener {

    default void onFetchStarted(String requestUrl) {
    }

    void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken);
}
