package com.termux.app.voiceconsole;

import java.io.IOException;

final class InsecureConsoleUrlException extends IOException {

    InsecureConsoleUrlException(String message) {
        super(message);
    }
}
