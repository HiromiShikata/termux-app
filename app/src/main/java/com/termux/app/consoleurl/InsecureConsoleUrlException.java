package com.termux.app.consoleurl;

import java.io.IOException;

public final class InsecureConsoleUrlException extends IOException {

    public InsecureConsoleUrlException(String scheme, String host) {
        super("Console URL scheme " + scheme + " for host " + host
            + " is insecure; use an https:// address.");
    }
}
