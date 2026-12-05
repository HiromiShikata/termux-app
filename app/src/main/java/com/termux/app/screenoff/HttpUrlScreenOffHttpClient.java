package com.termux.app.screenoff;

import com.termux.app.consoleurl.ConsoleUrlTransportPolicy;
import com.termux.app.sessiondefinition.SessionDefinitionUrlRedactor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class HttpUrlScreenOffHttpClient implements ScreenOffHttpClient {

    private static final int TIMEOUT_MILLIS = 15_000;

    @Override
    public String fetchConfig(String url, Map<String, String> headers) throws IOException {
        ConsoleUrlTransportPolicy.requireHttpsOrLoopback(url);
        HttpURLConnection connection = open(url, "GET", headers);
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("screen-off config returned HTTP status " + status + " for "
                    + SessionDefinitionUrlRedactor.redactAccessToken(url));
            }
            return read(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    @Override
    public int postEvent(ScreenOffEventRequest request) throws IOException {
        ConsoleUrlTransportPolicy.requireHttpsOrLoopback(request.getUrl());
        HttpURLConnection connection = open(request.getUrl(), "POST", request.getHeaders());
        connection.setDoOutput(true);
        try {
            try (OutputStream output = connection.getOutputStream()) {
                output.write(request.getBody().getBytes(StandardCharsets.UTF_8));
            }
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection open(String url, String method, Map<String, String> headers)
        throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod(method);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        for (Map.Entry<String, String> header : headers.entrySet()) {
            connection.setRequestProperty(header.getKey(), header.getValue());
        }
        return connection;
    }

    private static String read(InputStream input) throws IOException {
        try (InputStream stream = input) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            return output.toString(StandardCharsets.UTF_8.name());
        }
    }
}
