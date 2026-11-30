package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionCleartextTrafficTest {

    @Test
    public void nonLoopbackHttpSessionDefinitionUrlIsRefusedBeforeConnection() {
        IOException failure = Assert.assertThrows(IOException.class, () ->
            new HttpSessionDefinitionDocumentFetcher().fetch(
                "http://example.invalid/index.json?k=session-token"));

        Assert.assertEquals(
            com.termux.app.consoleurl.InsecureConsoleUrlException.class, failure.getClass());
        Assert.assertFalse(failure.getMessage().contains("session-token"));
    }

    @Test
    public void loopbackHttpSessionDefinitionUrlRemainsFetchable() throws IOException {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            Thread responder = new Thread(() -> respondTo(server));
            responder.start();

            String document = new HttpSessionDefinitionDocumentFetcher().fetch(
                "http://127.0.0.1:" + server.getLocalPort() + "/index.json");

            Assert.assertEquals("{}", document);
        }
    }

    private static void respondTo(ServerSocket server) {
        try (Socket socket = server.accept()) {
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            OutputStream output = socket.getOutputStream();
            output.write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.length
                + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            output.write(body);
            output.flush();
        } catch (IOException ignored) {
        }
    }
}
