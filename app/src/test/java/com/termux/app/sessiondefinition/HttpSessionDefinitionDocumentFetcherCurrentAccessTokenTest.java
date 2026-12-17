package com.termux.app.sessiondefinition;

import com.sun.net.httpserver.HttpServer;

import org.junit.Assert;
import org.junit.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class HttpSessionDefinitionDocumentFetcherCurrentAccessTokenTest {

    private static final class RecordingListener implements SessionDefinitionCurrentAccessTokenListener {
        final List<String> responseUrls = new ArrayList<>();
        final List<String> tokens = new ArrayList<>();

        @Override
        public void onCurrentAccessTokenReceived(String responseUrl, String currentAccessToken) {
            responseUrls.add(responseUrl);
            tokens.add(currentAccessToken);
        }
    }

    private static HttpServer serve(String path, String currentAccessTokenHeaderValue) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(path, exchange -> {
            if (currentAccessTokenHeaderValue != null) {
                exchange.getResponseHeaders().add(SessionDefinitionAccessTokenRotation.CURRENT_ACCESS_TOKEN_HEADER,
                    currentAccessTokenHeaderValue);
            }
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        return server;
    }

    @Test
    public void fetchReportsTheCurrentAccessTokenHeaderWithTheResponseUrl() throws Exception {
        HttpServer server = serve("/doc.json", "NEW-TOKEN");
        try {
            RecordingListener listener = new RecordingListener();
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/doc.json?k=OLD";

            new HttpSessionDefinitionDocumentFetcher(listener).fetch(url);

            Assert.assertEquals(1, listener.tokens.size());
            Assert.assertEquals("NEW-TOKEN", listener.tokens.get(0));
            Assert.assertEquals(url.substring(0, url.indexOf('?')), listener.responseUrls.get(0));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void fetchWithoutTheHeaderDoesNotNotifyTheListener() throws Exception {
        HttpServer server = serve("/doc.json", null);
        try {
            RecordingListener listener = new RecordingListener();

            new HttpSessionDefinitionDocumentFetcher(listener)
                .fetch("http://127.0.0.1:" + server.getAddress().getPort() + "/doc.json");

            Assert.assertTrue(listener.tokens.isEmpty());
        } finally {
            server.stop(0);
        }
    }
}
