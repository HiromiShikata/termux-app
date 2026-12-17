package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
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

    /** Serves one HTTP response on a loopback socket, optionally carrying the current access token header. */
    private static final class OneShotLoopbackServer implements AutoCloseable {
        private final ServerSocket serverSocket;
        private final Thread thread;

        OneShotLoopbackServer(String extraHeaderLine) throws IOException {
            serverSocket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
            thread = new Thread(() -> {
                try (Socket socket = serverSocket.accept()) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    String line;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {
                        // drain request headers
                    }
                    byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
                    String head = "HTTP/1.1 200 OK\r\n"
                        + (extraHeaderLine == null ? "" : extraHeaderLine + "\r\n")
                        + "Content-Length: " + body.length + "\r\n"
                        + "Connection: close\r\n\r\n";
                    OutputStream out = socket.getOutputStream();
                    out.write(head.getBytes(StandardCharsets.UTF_8));
                    out.write(body);
                    out.flush();
                } catch (IOException ignored) {
                    // the client-side assertion reports any failure
                }
            });
            thread.start();
        }

        int port() {
            return serverSocket.getLocalPort();
        }

        @Override
        public void close() throws IOException {
            serverSocket.close();
        }
    }

    @Test
    public void fetchReportsTheCurrentAccessTokenHeaderWithTheResponseUrl() throws Exception {
        try (OneShotLoopbackServer server = new OneShotLoopbackServer(
            SessionDefinitionAccessTokenRotation.CURRENT_ACCESS_TOKEN_HEADER + ": NEW-TOKEN")) {
            RecordingListener listener = new RecordingListener();
            String documentUrl = "http://127.0.0.1:" + server.port() + "/doc.json";

            new HttpSessionDefinitionDocumentFetcher(listener).fetch(documentUrl + "?k=OLD");

            Assert.assertEquals(1, listener.tokens.size());
            Assert.assertEquals("NEW-TOKEN", listener.tokens.get(0));
            Assert.assertEquals(documentUrl + "?k=OLD", listener.responseUrls.get(0));
        }
    }

    @Test
    public void fetchWithoutTheHeaderDoesNotNotifyTheListener() throws Exception {
        try (OneShotLoopbackServer server = new OneShotLoopbackServer(null)) {
            RecordingListener listener = new RecordingListener();

            new HttpSessionDefinitionDocumentFetcher(listener)
                .fetch("http://127.0.0.1:" + server.port() + "/doc.json");

            Assert.assertTrue(listener.tokens.isEmpty());
        }
    }
}
