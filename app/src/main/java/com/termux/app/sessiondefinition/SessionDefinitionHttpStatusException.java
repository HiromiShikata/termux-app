package com.termux.app.sessiondefinition;

import java.io.IOException;

public final class SessionDefinitionHttpStatusException extends IOException {

    private final int statusCode;

    public SessionDefinitionHttpStatusException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
