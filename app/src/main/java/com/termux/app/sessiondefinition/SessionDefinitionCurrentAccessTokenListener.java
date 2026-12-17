package com.termux.app.sessiondefinition;

public interface SessionDefinitionCurrentAccessTokenListener {

    void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken);
}
