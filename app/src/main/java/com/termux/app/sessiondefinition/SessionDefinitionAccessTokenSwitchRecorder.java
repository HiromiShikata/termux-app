package com.termux.app.sessiondefinition;

public interface SessionDefinitionAccessTokenSwitchRecorder {

    void record(String oldUrl, String newUrl);
}
