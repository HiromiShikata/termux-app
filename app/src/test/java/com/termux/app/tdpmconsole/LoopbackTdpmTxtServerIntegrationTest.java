package com.termux.app.tdpmconsole;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionUrlStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class LoopbackTdpmTxtServerIntegrationTest {

    @Test
    public void servesGetOverLoopbackSocket() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        LoopbackTdpmTxtServer server = newServer("endpoint body\n", diagnostics);
        server.start();
        try {
            String response = request(server.boundPort(), "GET /tdpm.txt HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n");
            assertTrue(response.startsWith("HTTP/1.1 200 OK\r\n"));
            assertTrue(response.endsWith("endpoint body\n"));
        } finally {
            server.stop();
        }
    }

    @Test
    public void hostHeaderNamingLoopbackAddressIsServed() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        RecordingFetcher fetcher = new RecordingFetcher("endpoint body\n");
        LoopbackTdpmTxtServer server = newServer(fetcher, diagnostics);
        server.start();
        try {
            String response = request(server.boundPort(), "GET /tdpm.txt HTTP/1.1\r\nHost: 127.0.0.1:"
                + server.boundPort() + "\r\n\r\n");
            assertTrue(response.startsWith("HTTP/1.1 200 OK\r\n"));
            assertTrue(response.endsWith("endpoint body\n"));
        } finally {
            server.stop();
        }
    }

    @Test
    public void hostHeaderNamingLoopbackAddressWithoutPortIsServed() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        RecordingFetcher fetcher = new RecordingFetcher("endpoint body\n");
        LoopbackTdpmTxtServer server = newServer(fetcher, diagnostics);
        server.start();
        try {
            String response = request(server.boundPort(), "GET /tdpm.txt HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n");
            assertTrue(response.startsWith("HTTP/1.1 200 OK\r\n"));
            assertTrue(response.endsWith("endpoint body\n"));
        } finally {
            server.stop();
        }
    }

    @Test
    public void unexpectedHostHeaderIsRejected() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        RecordingFetcher fetcher = new RecordingFetcher("endpoint body\n");
        LoopbackTdpmTxtServer server = newServer(fetcher, diagnostics);
        server.start();
        try {
            String[][] cases = {
                {"attacker.example", "421"},
                {"localhost:" + server.boundPort(), "421"},
                {"127.0.0.1:1", "421"},
                {"[::1]:" + server.boundPort(), "421"},
                {null, "421"}
            };
            for (String[] testCase : cases) {
                fetcher.requestedUrls.clear();
                String hostHeader = testCase[0] == null ? "" : "Host: " + testCase[0] + "\r\n";
                String response = request(server.boundPort(), "GET /tdpm.txt HTTP/1.1\r\n"
                    + hostHeader + "\r\n");
                assertTrue(response.startsWith("HTTP/1.1 " + testCase[1]
                    + " Misdirected Request\r\n"));
                assertTrue(response.endsWith("Host not allowed.\n"));
                assertEquals(0, fetcher.requestedUrls.size());
            }
        } finally {
            server.stop();
        }
    }

    @Test
    public void mapsPostAndUnknownPathThroughResponder() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        LoopbackTdpmTxtServer server = newServer("unused", diagnostics);
        server.start();
        try {
            String postResponse = request(server.boundPort(), "POST /tdpm.txt HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n");
            String unknownResponse = request(server.boundPort(), "GET /unknown HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n");
            assertTrue(postResponse.startsWith("HTTP/1.1 405 Method Not Allowed\r\n"));
            assertTrue(postResponse.endsWith("Only GET is served.\n"));
            assertTrue(unknownResponse.startsWith("HTTP/1.1 404 Not Found\r\n"));
            assertTrue(unknownResponse.endsWith("Not Found.\n"));
        } finally {
            server.stop();
        }
    }

    @Test
    public void rejectsMalformedRequestLine() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        LoopbackTdpmTxtServer server = newServer("unused", diagnostics);
        server.start();
        try {
            String response = request(server.boundPort(), "malformed\r\nHost: 127.0.0.1\r\n\r\n");
            assertTrue(response.startsWith("HTTP/1.1 400 Bad Request\r\n"));
            assertTrue(response.endsWith("Bad Request.\n"));
        } finally {
            server.stop();
        }
    }

    @Test
    public void recordsBindFailureWithoutThrowing() throws Exception {
        ServerSocket occupied = new ServerSocket(0);
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        LoopbackTdpmTxtServer server = newServer(occupied.getLocalPort(), diagnostics);
        try {
            server.start();
            assertEquals(singleton("bind-failed"), diagnostics.reasons);
        } finally {
            server.stop();
            occupied.close();
        }
    }

    @Test
    public void slowDripClientIsClosedWithinTheRequestDeadline() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        LoopbackTdpmTxtServer server = newServer("endpoint body\n", diagnostics);
        server.start();
        try {
            try (Socket socket = new Socket("127.0.0.1", server.boundPort())) {
                socket.setSoTimeout(100);
                OutputStream output = socket.getOutputStream();
                output.write('G');
                output.flush();
                long firstByteNanos = System.nanoTime();
                long nextByteNanos = firstByteNanos + 1_000_000_000L;
                long deadlineNanos = firstByteNanos + 8_000_000_000L;
                boolean closed = false;
                while (System.nanoTime() < deadlineNanos) {
                    try {
                        closed = socket.getInputStream().read() == -1;
                    } catch (SocketTimeoutException exception) {
                        closed = false;
                    } catch (IOException exception) {
                        closed = true;
                    }
                    if (closed) {
                        break;
                    }
                    if (System.nanoTime() >= nextByteNanos) {
                        output.write('E');
                        output.flush();
                        nextByteNanos += 1_000_000_000L;
                    }
                }
                long elapsedNanos = System.nanoTime() - firstByteNanos;
                assertTrue(closed);
                assertTrue(elapsedNanos <= 8_000_000_000L);
            }

            String response = request(server.boundPort(), "GET /tdpm.txt HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n");
            assertTrue(response.startsWith("HTTP/1.1 200 OK\r\n"));
        } finally {
            server.stop();
        }
    }

    @Test
    public void stopIsIdempotent() throws Exception {
        RecordingDiagnostics diagnostics = new RecordingDiagnostics();
        LoopbackTdpmTxtServer server = newServer("unused", diagnostics);
        server.start();
        server.stop();
        server.stop();
    }

    private static LoopbackTdpmTxtServer newServer(String body, RecordingDiagnostics diagnostics) {
        return newServer(0, body, diagnostics);
    }

    private static LoopbackTdpmTxtServer newServer(RecordingFetcher fetcher,
                                                    RecordingDiagnostics diagnostics) {
        return new LoopbackTdpmTxtServer(0, new TdpmTxtEndpointResponder(
            new FakeUrlStore("https://host/console.json?k=TOKEN"), fetcher, diagnostics), diagnostics);
    }

    private static LoopbackTdpmTxtServer newServer(int port, RecordingDiagnostics diagnostics) {
        return newServer(port, "unused", diagnostics);
    }

    private static LoopbackTdpmTxtServer newServer(int port, String body, RecordingDiagnostics diagnostics) {
        return new LoopbackTdpmTxtServer(port, new TdpmTxtEndpointResponder(
                new FakeUrlStore("https://host/console.json?k=TOKEN"),
                new FixedFetcher(body), diagnostics), diagnostics);
    }

    private static String request(int port, String request) throws IOException {
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.setSoTimeout(3000);
            OutputStream output = socket.getOutputStream();
            output.write(request.getBytes(StandardCharsets.UTF_8));
            output.flush();
            socket.shutdownOutput();
            InputStream input = socket.getInputStream();
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            byte[] buffer = new byte[256];
            int read;
            while ((read = input.read(buffer)) != -1) {
                response.write(buffer, 0, read);
            }
            return response.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static List<String> singleton(String value) {
        List<String> values = new ArrayList<>();
        values.add(value);
        return values;
    }

    private static final class FakeUrlStore implements SessionDefinitionUrlStore {
        private String storedUrl;

        private FakeUrlStore(String storedUrl) {
            this.storedUrl = storedUrl;
        }

        @Override
        public String getStoredUrl() {
            return storedUrl;
        }

        @Override
        public void setStoredUrl(String url) {
            storedUrl = url;
        }
    }

    private static final class FixedFetcher implements SessionDefinitionDocumentFetcher {
        private final String body;

        private FixedFetcher(String body) {
            this.body = body;
        }

        @Override
        public String fetch(String url) {
            return body;
        }
    }

    private static final class RecordingFetcher implements SessionDefinitionDocumentFetcher {
        private final String body;
        private final List<String> requestedUrls = new ArrayList<>();

        private RecordingFetcher(String body) {
            this.body = body;
        }

        @Override
        public String fetch(String url) {
            requestedUrls.add(url);
            return body;
        }
    }

    private static final class RecordingDiagnostics implements TdpmTxtEndpointDiagnosticsRecorder {
        private final List<String> reasons = new ArrayList<>();

        @Override
        public void recordFailure(String reason) {
            reasons.add(reason);
        }
    }
}
