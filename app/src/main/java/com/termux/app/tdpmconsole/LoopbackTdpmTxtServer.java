package com.termux.app.tdpmconsole;

import com.termux.shared.logger.Logger;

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
    private static final String LOG_TAG = "LoopbackTdpmTxtServer";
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
            Logger.logError(LOG_TAG, "Loopback bind failed: " + exception.getClass().getSimpleName());
        }
    }

    public int boundPort() { return boundPort; }

    public synchronized void stop() {
        ServerSocket socket = serverSocket;
        serverSocket = null;
        boundPort = -1;
        if (socket != null) {
            try { socket.close(); }
            catch (IOException exception) { Logger.logError(LOG_TAG, "Loopback close failed: " + exception.getClass().getSimpleName()); }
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
                if (serverSocket != null) Logger.logError(LOG_TAG, "Accept failed: " + exception.getClass().getSimpleName());
            }
        }
    }

    private void handleConnection(Socket socket, long acceptedNanos) {
        try (Socket connection = socket) {
            RequestLine requestLine;
            try {
                requestLine = readRequestLine(connection, connection.getInputStream(),
                    acceptedNanos + TimeUnit.SECONDS.toNanos(5));
            } catch (RequestDeadlineExceededException exception) {
                return;
            } catch (RequestHeadTooLargeException exception) {
                writeResponse(connection.getOutputStream(),
                    response(431, "Request Header Fields Too Large", "Request head too large.\n"));
                return;
            }
            TdpmTxtHttpResponse response = requestLine == null
                ? response(400, "Bad Request", "Bad Request.\n") : responder.respond(requestLine.method, requestLine.target);
            writeResponse(connection.getOutputStream(), response);
        } catch (SocketTimeoutException exception) {
            Logger.logError(LOG_TAG, "Connection timed out");
        } catch (IOException exception) {
            Logger.logError(LOG_TAG, "Connection failed: " + exception.getClass().getSimpleName());
        }
    }

    static RequestLine parseRequestLine(String line) {
        if (line == null) return null;
        String[] parts = line.split(" ", -1);
        if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty()
            || !parts[2].matches("HTTP/[0-9]\\.[0-9]")) return null;
        return new RequestLine(parts[0], parts[1]);
    }

    private static RequestLine readRequestLine(Socket connection, InputStream input, long deadlineNanos)
        throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int previous = -1;
        int current;
        boolean blankLine = false;
        while (true) {
            long remainingNanos = deadlineNanos - System.nanoTime();
            if (remainingNanos <= 0) {
                Logger.logError(LOG_TAG, "Connection timed out");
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
        if (!blankLine) return null;
        String text = head.toString(StandardCharsets.ISO_8859_1.name());
        int lineEnd = text.indexOf("\r\n");
        return parseRequestLine(lineEnd < 0 ? null : text.substring(0, lineEnd));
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

    private static void writeAndClose(Socket socket, TdpmTxtHttpResponse response) {
        try (Socket connection = socket) { writeResponse(connection.getOutputStream(), response); }
        catch (IOException exception) { Logger.logError(LOG_TAG, "Rejected connection failed: " + exception.getClass().getSimpleName()); }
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
}
