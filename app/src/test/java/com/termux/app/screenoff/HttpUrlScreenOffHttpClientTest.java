package com.termux.app.screenoff;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class HttpUrlScreenOffHttpClientTest {

    @Test
    public void fetchConfigSendsGetHeadersAndReturnsTheSuccessBody() throws Exception {
        try (LoopbackHttpServer server = new LoopbackHttpServer(200, "{\"version\":1}")) {
            HttpUrlScreenOffHttpClient client = new HttpUrlScreenOffHttpClient();
            Map<String, String> headers = new HashMap<>();
            headers.put("x-pv-token", "session-token");

            String body = client.fetchConfig(server.url("/config"), headers);

            Request request = server.request();
            assertEquals("GET /config HTTP/1.1", request.requestLine);
            assertEquals("session-token", request.headers.get("x-pv-token"));
            assertEquals("{\"version\":1}", body);
        }
    }

    @Test
    public void fetchConfigRejectsNonSuccessAndRedactsTheAccessToken() throws Exception {
        try (LoopbackHttpServer server = new LoopbackHttpServer(503, "unavailable")) {
            IOException error = assertThrows(IOException.class,
                () -> new HttpUrlScreenOffHttpClient().fetchConfig(server.url("/config?k=secret"),
                    new HashMap<>()));

            assertTrue(error.getMessage().contains("503"));
            assertFalse(error.getMessage().contains("secret"));
            assertEquals("GET /config?k=secret HTTP/1.1", server.request().requestLine);
        }
    }

    @Test
    public void fetchConfigRejectsNonHttpsNonLoopbackBeforeConnecting() {
        IOException error = assertThrows(IOException.class,
            () -> new HttpUrlScreenOffHttpClient().fetchConfig("http://example.com/config",
                new HashMap<>()));

        assertTrue(error instanceof IOException);
    }

    @Test
    public void postEventSendsHeadersAndExactBodyAndReturnsSuccessStatus() throws Exception {
        try (LoopbackHttpServer server = new LoopbackHttpServer(200, "ignored")) {
            ScreenOffEventRequest request = request(server.url("/events"), "bearer-token");

            int status = new HttpUrlScreenOffHttpClient().postEvent(request);

            Request received = server.request();
            assertEquals(200, status);
            assertEquals("POST /events HTTP/1.1", received.requestLine);
            assertEquals("Bearer bearer-token", received.headers.get("authorization"));
            assertEquals("application/json", received.headers.get("content-type"));
            assertEquals("{\"event\":\"screen_off\",\"device_timestamp_utc\":\"1970-01-01T00:00:00Z\"}",
                received.body);
        }
    }

    @Test
    public void postEventReturnsUnauthorizedStatus() throws Exception {
        try (LoopbackHttpServer server = new LoopbackHttpServer(401, "unauthorized")) {
            int status = new HttpUrlScreenOffHttpClient().postEvent(
                request(server.url("/events"), "bearer-token"));

            assertEquals(401, status);
            assertEquals("POST /events HTTP/1.1", server.request().requestLine);
        }
    }

    @Test
    public void postEventRejectsNonHttpsNonLoopbackBeforeConnecting() throws Exception {
        ScreenOffEventRequest request = requestWithEndpoint("http://example.com/events", "event-body",
            "bearer-token");

        IOException error = assertThrows(IOException.class,
            () -> new HttpUrlScreenOffHttpClient().postEvent(request));

        assertTrue(error instanceof IOException);
    }

    private static ScreenOffEventRequest request(String url, String bearerToken) {
        return ScreenOffEventRequest.build(
            ScreenOffReceiverConfig.parse("{\"version\":1,\"endpointUrl\":\"" + url
                + "\",\"bearerToken\":\"" + bearerToken + "\"}"), 0L);
    }

    private static ScreenOffEventRequest requestWithEndpoint(String url, String body, String bearerToken)
        throws Exception {
        java.lang.reflect.Constructor<ScreenOffEventRequest> constructor =
            ScreenOffEventRequest.class.getDeclaredConstructor(String.class, Map.class, String.class);
        constructor.setAccessible(true);
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer " + bearerToken);
        headers.put("Content-Type", "application/json");
        return constructor.newInstance(url, headers, body);
    }

    private static final class Request {
        private final String requestLine;
        private final Map<String, String> headers;
        private final String body;

        private Request(String requestLine, Map<String, String> headers, String body) {
            this.requestLine = requestLine;
            this.headers = headers;
            this.body = body;
        }
    }

    private static final class LoopbackHttpServer implements AutoCloseable {
        private final ServerSocket serverSocket;
        private final int responseStatus;
        private final byte[] responseBody;
        private final Thread thread;
        private volatile Request request;
        private volatile IOException failure;

        private LoopbackHttpServer(int responseStatus, String responseBody) throws IOException {
            serverSocket = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"));
            this.responseStatus = responseStatus;
            this.responseBody = responseBody.getBytes(StandardCharsets.UTF_8);
            thread = new Thread(this::serve);
            thread.start();
        }

        private String url(String path) {
            return "http://127.0.0.1:" + serverSocket.getLocalPort() + path;
        }

        private Request request() throws Exception {
            thread.join(5000);
            if (failure != null) throw failure;
            assertTrue("loopback server did not receive a request", request != null);
            return request;
        }

        private void serve() {
            try (Socket socket = serverSocket.accept()) {
                request = readRequest(socket.getInputStream());
                OutputStream output = socket.getOutputStream();
                output.write(("HTTP/1.1 " + responseStatus + " Response\r\nContent-Length: "
                    + responseBody.length + "\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
                output.write(responseBody);
                output.flush();
            } catch (IOException error) {
                failure = error;
            }
        }

        private static Request readRequest(InputStream input) throws IOException {
            BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.US_ASCII));
            String requestLine = reader.readLine();
            Map<String, String> headers = new HashMap<>();
            String line;
            while (!(line = reader.readLine()).isEmpty()) {
                int separator = line.indexOf(':');
                headers.put(line.substring(0, separator).toLowerCase(), line.substring(separator + 1).trim());
            }
            int contentLength = Integer.parseInt(headers.getOrDefault("content-length", "0"));
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            for (int index = 0; index < contentLength; index++) body.write(reader.read());
            return new Request(requestLine, headers, body.toString(StandardCharsets.UTF_8.name()));
        }

        @Override
        public void close() throws Exception {
            serverSocket.close();
            thread.join(5000);
        }
    }
}
