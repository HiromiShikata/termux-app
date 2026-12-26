package com.termux.app.tdpmconsole;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class LoopbackTdpmTxtServer {

    public static final int PORT = 47631;
    public static final String BIND_ADDRESS = "127.0.0.1";
    private static final int MAX_REQUEST_HEAD_BYTES = 8192;

    private final int port;
    private final TdpmTxtEndpointResponder responder;
    private final TdpmTxtEndpointDiagnosticsRecorder diagnostics;
    private final ThreadPoolExecutor connectionExecutor = new ThreadPoolExecutor(2, 2, 0L,
        TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(4));
    private volatile ServerSocket serverSocket;
    private volatile Thread acceptThread;
    private volatile int boundPort = -1;

    public LoopbackTdpmTxtServer(int port, TdpmTxtEndpointResponder responder,
                                 TdpmTxtEndpointDiagnosticsRecorder diagnostics) {
        this.port = port;
        this.responder = responder;
        this.diagnostics = diagnostics;
    }

    public synchronized void start() {
        if (serverSocket != null) return;
        try {
            ServerSocket socket = new ServerSocket(port, 50, InetAddress.getByName(BIND_ADDRESS));
            serverSocket = socket;
            boundPort = socket.getLocalPort();
            acceptThread = new Thread(this::acceptConnections, "tdpm-txt-accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
        } catch (IOException exception) {
            diagnostics.recordFailure("bind-failed");
        }
    }

    public int boundPort() { return boundPort; }

    public synchronized void stop() {
        ServerSocket socket = serverSocket;
        serverSocket = null;
        boundPort = -1;
        if (socket != null) {
            try { socket.close(); }
            catch (IOException exception) { diagnostics.recordFailure("close-failed"); }
        }
        connectionExecutor.shutdownNow();
    }

    private void acceptConnections() {
        ServerSocket listening = serverSocket;
        if (listening == null) return;
        while (serverSocket != null) {
            try {
                Socket socket = listening.accept();
                long acceptedNanos = System.nanoTime();
                try { connectionExecutor.execute(() -> handleConnection(socket, acceptedNanos)); }
                catch (RejectedExecutionException exception) {
                    writeAndClose(socket, response503());
                }
            } catch (IOException exception) {
                if (serverSocket != null) diagnostics.recordFailure("accept-failed");
            }
        }
    }

    private void handleConnection(Socket socket, long acceptedNanos) {
        try (Socket connection = socket) {
            RequestHead requestHead;
            try {
                requestHead = readRequestHead(connection, connection.getInputStream(),
                    acceptedNanos + TimeUnit.SECONDS.toNanos(5));
            } catch (RequestDeadlineExceededException exception) {
                diagnostics.recordFailure("connection-failed");
                return;
            } catch (RequestHeadTooLargeException exception) {
                writeResponse(connection.getOutputStream(),
                    response(431, "Request Header Fields Too Large", "Request head too large.\n"));
                return;
            }
            TdpmTxtHttpResponse response;
            if (requestHead.requestLine == null) {
                response = response(400, "Bad Request", "Bad Request.\n");
            } else if (!isAllowedHost(requestHead.hostHeaderValue)) {
                response = response(421, "Misdirected Request", "Host not allowed.\n");
            } else {
                response = responder.respond(requestHead.requestLine.method, requestHead.requestLine.target);
            }
            writeResponse(connection.getOutputStream(), response);
        } catch (SocketTimeoutException exception) {
            diagnostics.recordFailure("connection-failed");
        } catch (IOException exception) {
            diagnostics.recordFailure("connection-failed");
        }
    }

    static RequestLine parseRequestLine(String line) {
        if (line == null) return null;
        String[] parts = line.split(" ", -1);
        if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty()
            || !parts[2].matches("HTTP/[0-9]\\.[0-9]")) return null;
        return new RequestLine(parts[0], parts[1]);
    }

    private boolean isAllowedHost(String hostHeaderValue) {
        return "127.0.0.1".equals(hostHeaderValue)
            || ("127.0.0.1:" + boundPort).equals(hostHeaderValue);
    }

    private static RequestHead readRequestHead(Socket connection, InputStream input, long deadlineNanos)
        throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int previous = -1;
        int current;
        boolean blankLine = false;
        while (true) {
            long remainingNanos = deadlineNanos - System.nanoTime();
            if (remainingNanos <= 0) {
                throw new RequestDeadlineExceededException();
            }
            long remainingMillis = TimeUnit.NANOSECONDS.toMillis(remainingNanos);
            connection.setSoTimeout((int) Math.max(1L, Math.min(Integer.MAX_VALUE, remainingMillis)));
            current = input.read();
            if (current == -1) break;
            head.write(current);
            if (head.size() > MAX_REQUEST_HEAD_BYTES) throw new RequestHeadTooLargeException();
            if (previous == '\r' && current == '\n') {
                byte[] bytes = head.toByteArray();
                int length = bytes.length;
                if (length >= 4 && bytes[length - 4] == '\r' && bytes[length - 3] == '\n'
                    && bytes[length - 2] == '\r' && bytes[length - 1] == '\n') { blankLine = true; break; }
            }
            previous = current;
        }
        if (!blankLine) return new RequestHead(null, null);
        String text = head.toString(StandardCharsets.ISO_8859_1.name());
        String[] lines = text.split("\\r\\n", -1);
        RequestLine requestLine = parseRequestLine(lines.length == 0 ? null : lines[0]);
        String hostHeaderValue = null;
        for (int lineIndex = 1; lineIndex < lines.length; lineIndex++) {
            String line = lines[lineIndex];
            int colonIndex = line.indexOf(':');
            if (colonIndex <= 0 || !"Host".equalsIgnoreCase(line.substring(0, colonIndex))) continue;
            if (hostHeaderValue != null) return new RequestHead(requestLine, null);
            hostHeaderValue = trimHorizontalWhitespace(line.substring(colonIndex + 1));
        }
        return new RequestHead(requestLine, hostHeaderValue);
    }

    private static String trimHorizontalWhitespace(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && (value.charAt(start) == ' ' || value.charAt(start) == '\t')) start++;
        while (end > start && (value.charAt(end - 1) == ' ' || value.charAt(end - 1) == '\t')) end--;
        return value.substring(start, end);
    }

    private static void writeResponse(OutputStream output, TdpmTxtHttpResponse response) throws IOException {
        byte[] body = response.body().getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 " + response.statusCode() + " " + response.reasonPhrase() + "\r\n"
            + "Content-Type: " + response.contentType() + "\r\n"
            + "Content-Length: " + body.length + "\r\n"
            + "Cache-Control: no-store\r\nConnection: close\r\n\r\n";
        output.write(headers.getBytes(StandardCharsets.ISO_8859_1));
        output.write(body);
        output.flush();
    }

    private void writeAndClose(Socket socket, TdpmTxtHttpResponse response) {
        try (Socket connection = socket) { writeResponse(connection.getOutputStream(), response); }
        catch (IOException exception) { diagnostics.recordFailure("connection-failed"); }
    }

    private static TdpmTxtHttpResponse response(int statusCode, String reasonPhrase, String body) {
        return new TdpmTxtHttpResponse(statusCode, reasonPhrase, "text/plain; charset=utf-8", body);
    }

    private static TdpmTxtHttpResponse response503() {
        return response(503, "Service Unavailable", "Too many requests in progress.\n");
    }

    private static final class RequestHeadTooLargeException extends IOException {
    }

    private static final class RequestDeadlineExceededException extends IOException {
    }

    static final class RequestLine {
        final String method;
        final String target;
        RequestLine(String method, String target) { this.method = method; this.target = target; }
    }

    private static final class RequestHead {
        final RequestLine requestLine;
        final String hostHeaderValue;
        RequestHead(RequestLine requestLine, String hostHeaderValue) {
            this.requestLine = requestLine;
            this.hostHeaderValue = hostHeaderValue;
        }
    }
}
