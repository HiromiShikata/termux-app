package com.termux.app.consoleurl;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;

public final class ConsoleUrlTransportPolicy {

    private ConsoleUrlTransportPolicy() {
    }

    public static void requireHttpsOrLoopback(String url) throws IOException {
        URL parsedUrl;
        try {
            parsedUrl = new URL(url);
        } catch (MalformedURLException malformedUrl) {
            return;
        }
        String protocol = parsedUrl.getProtocol();
        String host = parsedUrl.getHost();
        if ("https".equalsIgnoreCase(protocol)
            || "localhost".equalsIgnoreCase(host)
            || "127.0.0.1".equals(host)
            || "::1".equals(host)
            || "[::1]".equals(host)) {
            return;
        }
        throw new InsecureConsoleUrlException(protocol, host);
    }
}
