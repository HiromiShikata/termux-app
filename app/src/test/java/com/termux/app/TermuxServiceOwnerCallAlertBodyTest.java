package com.termux.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.os.Looper;

import com.termux.app.terminal.CallToUserAlertNotifier;
import com.termux.app.terminal.CallToUserNotificationTags;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.terminal.TerminalSession;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.shadows.ShadowNotificationManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
public class TermuxServiceOwnerCallAlertBodyTest {

    private static final String SESSION_NAME =
        "https://github.com/example-owner/example-repo/issues/1";
    private static final String SCREEN_BODY = "screen text only";
    private static final String FULL_BODY = "synthetic full owner call body";

    private ServiceController<TermuxService> controller;
    private TermuxService service;
    private AnsweringServer server;
    private ShadowNotificationManager notifications;
    private String sessionHandle;

    @Before
    public void setUp() throws Exception {
        server = new AnsweringServer();
        server.start();
        TermuxShellManager.init(RuntimeEnvironment.getApplication());
        TermuxAppSharedPreferences.build(RuntimeEnvironment.getApplication(), true)
            .setSessionDefinitionUrl(server.indexUrl());
        controller = Robolectric.buildService(TermuxService.class).create();
        service = controller.get();
        notifications = Shadows.shadowOf((NotificationManager) RuntimeEnvironment.getApplication()
            .getSystemService(android.content.Context.NOTIFICATION_SERVICE));
    }

    @After
    public void tearDown() throws Exception {
        if (server != null) server.stop();
    }

    @Test
    public void updatesTheOngoingAlertWithTheFullOwnerCallBody() throws Exception {
        addRunningSession();
        server.answerWithDefinitionsAndOwnerCall();

        service.getCallToUserTagController().onSessionTextChanged(
            sessionHandle, "⏺ " + SCREEN_BODY + "\n<call-to-user>🔴</call-to-user>");

        Notification notification = awaitNotificationBody(FULL_BODY);
        Assert.assertEquals(FULL_BODY,
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertNotEquals(0, notification.flags & Notification.FLAG_ONGOING_EVENT);
    }

    @Test
    public void keepsTheScreenBodyWhenTheSessionDefinitionUrlIsEmpty() throws Exception {
        addRunningSession();
        TermuxAppSharedPreferences.build(RuntimeEnvironment.getApplication(), true)
            .setSessionDefinitionUrl("");

        service.getCallToUserTagController().onSessionTextChanged(
            sessionHandle, "⏺ " + SCREEN_BODY + "\n<call-to-user>🔴</call-to-user>");
        drainMainLooper();

        Notification notification = notifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), notificationId());
        Assert.assertNotNull(notification);
        Assert.assertEquals(SCREEN_BODY,
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
    }

    private Notification awaitNotificationBody(String expectedBody) throws InterruptedException {
        for (int attempt = 0; attempt < 2000; attempt++) {
            drainMainLooper();
            Notification notification = notifications.getNotification(
                CallToUserNotificationTags.tagFor(SESSION_NAME),
                notificationId());
            if (notification != null && notification.extras.getCharSequence(Notification.EXTRA_TEXT) != null
                && expectedBody.equals(notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())) {
                return notification;
            }
            Thread.sleep(5L);
        }
        Assert.fail("the owner-call body was not posted; request=" + server.lastRequest);
        return null;
    }

    private static void drainMainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static int notificationId() throws InterruptedException {
        try {
            Field field = CallToUserAlertNotifier.class.getDeclaredField("NOTIFICATION_ID");
            field.setAccessible(true);
            return field.getInt(null);
        } catch (ReflectiveOperationException reflectionFailure) {
            throw new AssertionError(reflectionFailure);
        }
    }

    private void addRunningSession() throws Exception {
        TerminalSession terminalSession = new TerminalSession(
            "/system/bin/sh", "/", new String[0], new String[0], 100, null);
        terminalSession.mSessionName = SESSION_NAME;
        sessionHandle = terminalSession.mHandle;
        Constructor<TermuxSession> constructor = TermuxSession.class.getDeclaredConstructor(
            TerminalSession.class, ExecutionCommand.class, TermuxSession.TermuxSessionClient.class,
            boolean.class);
        constructor.setAccessible(true);
        TermuxSession termuxSession = constructor.newInstance(terminalSession, null, null, false);
        Field shellManagerField = TermuxService.class.getDeclaredField("mShellManager");
        shellManagerField.setAccessible(true);
        TermuxShellManager shellManager = (TermuxShellManager) shellManagerField.get(service);
        shellManager.mTermuxSessions.add(termuxSession);
    }

    private static String ownerCallDocument() {
        return "---\nsessionName: \"https_//github_com/example-owner/example-repo/issues/1\"\n"
            + "calledAt: \"" + Instant.now().toString() + "\"\nbody: |2\n  " + FULL_BODY + "\n";
    }

    private static final class AnsweringServer {
        private ServerSocket serverSocket;
        private Thread acceptThread;
        private volatile boolean serveOwnerCall;
        private volatile String lastRequest = "";

        void start() throws IOException {
            serverSocket = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
            acceptThread = new Thread(() -> {
                while (!serverSocket.isClosed()) {
                    try (Socket socket = serverSocket.accept()) {
                        String request = readRequest(socket);
                        lastRequest = request;
                        String body = request.contains("call-to-user") && serveOwnerCall
                            ? ownerCallDocument()
                            : request.contains("index.json")
                                ? "{\"projects\":[\"example-project\"]}"
                                : "[{\"story\":\"synthetic-story\",\"urls\":[\""
                                    + SESSION_NAME + "\"]}]";
                        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                        OutputStream output = socket.getOutputStream();
                        output.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                            + bytes.length + "\r\nConnection: close\r\n\r\n")
                            .getBytes(StandardCharsets.UTF_8));
                        output.write(bytes);
                        output.flush();
                        socket.shutdownOutput();
                    } catch (IOException ignored) {
                        return;
                    }
                }
            });
            acceptThread.setDaemon(true);
            acceptThread.start();
        }

        void answerWithDefinitionsAndOwnerCall() {
            serveOwnerCall = true;
        }

        String indexUrl() {
            return "http://127.0.0.1:" + serverSocket.getLocalPort()
                + "/in-tmux-by-human/index.json?k=synthetic-token";
        }

        void stop() throws IOException, InterruptedException {
            serverSocket.close();
            acceptThread.join(5000L);
        }

        private static String readRequest(Socket socket) throws IOException {
            StringBuilder request = new StringBuilder();
            InputStream input = socket.getInputStream();
            int character;
            while ((character = input.read()) != -1) {
                request.append((char) character);
                if (request.length() >= 4
                    && request.substring(request.length() - 4).equals("\r\n\r\n")) break;
            }
            return request.toString();
        }
    }
}
