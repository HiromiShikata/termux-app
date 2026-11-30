package com.termux.app.consoleurl;

import java.io.IOException;

public final class InsecureConsoleUrlException extends IOException {

    public static final String MESSAGE_PREFIX = "Console URL scheme ";

    public InsecureConsoleUrlException(String scheme, String host) {
        super(MESSAGE_PREFIX + scheme + " for host " + host
            + " is insecure; use an https:// address.");
    }
}
