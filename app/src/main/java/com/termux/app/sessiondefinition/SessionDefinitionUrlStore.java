package com.termux.app.sessiondefinition;

public interface SessionDefinitionUrlStore {

    String getStoredUrl();

    void setStoredUrl(String url);

    default boolean compareAndSetStoredUrl(String expectedUrl, String replacementUrl) {
        synchronized (this) {
            if (!expectedUrl.equals(getStoredUrl())) {
                return false;
            }
            setStoredUrl(replacementUrl);
            return true;
        }
    }
}
