package com.termux.app.tdpmconsole;

import java.net.MalformedURLException;
import java.net.URL;

public final class TdpmConsoleTxtUrl {

    private TdpmConsoleTxtUrl() {
    }

    public static String fromStoredSessionDefinitionUrl(String storedUrl) {
        if (storedUrl == null || storedUrl.trim().isEmpty()) return null;
        try {
            URL url = new URL(storedUrl);
            String host = url.getHost();
            if (host == null || host.isEmpty()) return null;
            String token = findAccessToken(url.getQuery());
            if (token == null || token.isEmpty()) return null;
            String authority = host;
            if (host.indexOf(':') >= 0 && !host.startsWith("[")) authority = "[" + host + "]";
            if (url.getPort() >= 0) authority += ":" + url.getPort();
            return url.getProtocol() + "://" + authority + "/tdpm.txt?k=" + token;
        } catch (MalformedURLException exception) {
            return null;
        }
    }

    private static String findAccessToken(String query) {
        if (query == null) return null;
        for (String parameter : query.split("&", -1)) {
            int separator = parameter.indexOf('=');
            if (separator >= 0 && "k".equals(parameter.substring(0, separator))) {
                return parameter.substring(separator + 1);
            }
        }
        return null;
    }
}
