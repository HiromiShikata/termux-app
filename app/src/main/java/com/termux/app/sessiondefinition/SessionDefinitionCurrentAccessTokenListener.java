package com.termux.app.sessiondefinition;

public interface SessionDefinitionCurrentAccessTokenListener {

    default String onFetchStarted(String requestUrl) {
        return null;
    }

    void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken);

    default void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken,
                                              String fetchStartStoredUrl) {
        onCurrentAccessTokenReceived(responseUrl, currentAccessToken);
    }
}
