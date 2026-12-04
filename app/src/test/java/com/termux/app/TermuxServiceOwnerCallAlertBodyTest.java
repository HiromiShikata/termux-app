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
import org.robolectric.shadows.ShadowLog;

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
    private static final String SECOND_SESSION_NAME =
        "https://github.com/example-owner/example-repo/issues/2";
    private static final String SCREEN_BODY = "screen text only";
    private static final String FULL_BODY = "synthetic full owner call body";
    private static final String SECOND_FULL_BODY = "synthetic second owner call body";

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

    @Test
    public void keepsTheScreenBodyAndLogsWhenSessionDefinitionsInitiallyFail() throws Exception {
        addRunningSession();
        server.failNextDefinitionsRequest();

        service.getCallToUserTagController().onSessionTextChanged(
            sessionHandle, "⏺ " + SCREEN_BODY + "\n<call-to-user>🔴</call-to-user>");
        drainMainLooper();

        Notification notification = notifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), notificationId());
        Assert.assertNotNull(notification);
        Assert.assertEquals(SCREEN_BODY,
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertTrue(awaitLogContaining(android.util.Log.WARN, SESSION_NAME,
            "session definitions failed to load"));
    }

    @Test
    public void retriesSessionDefinitionsAndUpdatesTheAlertWithTheFullOwnerCallBody() throws Exception {
        addRunningSession();
        server.failNextDefinitionsRequest();
        server.answerWithDefinitionsAndOwnerCall();

        service.getCallToUserTagController().onSessionTextChanged(
            sessionHandle, "⏺ " + SCREEN_BODY + "\n<call-to-user>🔴</call-to-user>");

        Notification notification = awaitNotificationBody(FULL_BODY, 6000);
        Assert.assertEquals(FULL_BODY,
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
    }

    @Test
    public void keepsTheScreenBodyAndLogsWhenSessionIsNotInAnyProject() throws Exception {
        addRunningSession();
        server.answerWithDefinitionsForOtherSession();

        service.getCallToUserTagController().onSessionTextChanged(
            sessionHandle, "⏺ " + SCREEN_BODY + "\n<call-to-user>🔴</call-to-user>");
        drainMainLooper();

        Notification notification = notifications.getNotification(
            CallToUserNotificationTags.tagFor(SESSION_NAME), notificationId());
        Assert.assertNotNull(notification);
        Assert.assertEquals(SCREEN_BODY,
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertTrue(awaitLogContaining(SESSION_NAME, "failed at attempt 1 of 6"));
    }

    @Test
    public void refreshesSessionDefinitionsWhenASecondSessionAppearsInTheIndex() throws Exception {
        addRunningSession();
        server.answerWithDefinitionsAndOwnerCall();

        service.getCallToUserTagController().onSessionTextChanged(
            sessionHandle, "⏺ " + SCREEN_BODY + "\n<call-to-user>🔴</call-to-user>");
        awaitNotificationBodyFor(SESSION_NAME, FULL_BODY);

        server.answerWithSecondSessionDefinition();
        addRunningSessionFor(SECOND_SESSION_NAME);
        service.getCallToUserTagController().onSessionTextChanged(
            sessionHandle, "⏺ " + SCREEN_BODY + "\n<call-to-user>🔴</call-to-user>");

        Notification notification = awaitNotificationBodyFor(SECOND_SESSION_NAME, SECOND_FULL_BODY);
        Assert.assertEquals(SECOND_FULL_BODY,
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString());
        Assert.assertTrue(server.lastOwnerCallRequest.contains("/project-b/"));
    }

    private Notification awaitNotificationBody(String expectedBody) throws InterruptedException {
        return awaitNotificationBody(expectedBody, 2000);
    }

    private Notification awaitNotificationBody(String expectedBody, int maximumAttempts)
        throws InterruptedException {
        for (int attempt = 0; attempt < maximumAttempts; attempt++) {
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

    private Notification awaitNotificationBodyFor(String expectedSessionName, String expectedBody)
        throws InterruptedException {
        for (int attempt = 0; attempt < 2000; attempt++) {
            drainMainLooper();
            Notification notification = notifications.getNotification(
                CallToUserNotificationTags.tagFor(expectedSessionName),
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

    private static boolean hasLogContaining(String... fragments) {
        return hasLogContaining(-1, fragments);
    }

    private static boolean hasLogContaining(int type, String... fragments) {
        for (ShadowLog.LogItem logItem : ShadowLog.getLogs()) {
            if (type != -1 && logItem.type != type) continue;
            String message = logItem.msg == null ? "" : logItem.msg;
            boolean matches = true;
            for (String fragment : fragments) matches &= message.contains(fragment);
            if (matches) return true;
        }
        return false;
    }

    private static boolean awaitLogContaining(String... fragments) throws InterruptedException {
        return awaitLogContaining(-1, fragments);
    }

    private static boolean awaitLogContaining(int type, String... fragments) throws InterruptedException {
        for (int attempt = 0; attempt < 2000; attempt++) {
            drainMainLooper();
            if (hasLogContaining(type, fragments)) return true;
            Thread.sleep(5L);
        }
        return false;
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

    private void addRunningSessionFor(String sessionName) throws Exception {
        TerminalSession terminalSession = new TerminalSession(
            "/system/bin/sh", "/", new String[0], new String[0], 100, null);
        terminalSession.mSessionName = sessionName;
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

    private static String ownerCallDocument(String sessionName, String body) {
        return "---\nsessionName: \""
            + sessionName.replace("https://", "https_//").replace("github.com", "github_com")
            + "\"\n"
            + "calledAt: \"" + Instant.now().toString() + "\"\nbody: |2\n  " + body + "\n";
    }

    private static final class AnsweringServer {
        private ServerSocket serverSocket;
        private Thread acceptThread;
        private volatile boolean serveOwnerCall;
        private volatile boolean serveSecondSessionDefinition;
        private volatile boolean failNextDefinitions;
        private volatile boolean definitionsForOtherSession;
        private volatile String lastRequest = "";
        private volatile String lastOwnerCallRequest = "";

        void start() throws IOException {
            serverSocket = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
            acceptThread = new Thread(() -> {
                while (!serverSocket.isClosed()) {
                    try (Socket socket = serverSocket.accept()) {
                        String request = readRequest(socket);
                        lastRequest = request;
                        boolean failDefinitions = failNextDefinitions && request.contains("index");
                        if (failDefinitions) failNextDefinitions = false;
                        boolean validOwnerCallPath = request.contains("/example-project/")
                            || request.contains("/project-b/");
                        String body = request.contains("call-to-user") && serveOwnerCall
                            && validOwnerCallPath
                            ? request.contains("/project-b/")
                                ? ownerCallDocument(SECOND_SESSION_NAME, SECOND_FULL_BODY)
                                : ownerCallDocument(SESSION_NAME, FULL_BODY)
                            : request.contains("index.json")
                                ? serveSecondSessionDefinition
                                    ? "{\"projects\":[\"example-project\",\"project-b\"]}"
                                    : "{\"projects\":[\"example-project\"]}"
                                : serveSecondSessionDefinition && request.contains("project-b")
                                    ? "[{\"story\":\"synthetic-story\",\"urls\":[\""
                                        + SECOND_SESSION_NAME + "\"]}]"
                                    : "[{\"story\":\"synthetic-story\",\"urls\":[\""
                                        + (definitionsForOtherSession ? SECOND_SESSION_NAME : SESSION_NAME)
                                        + "\"]}]";
                        if (request.contains("call-to-user")) lastOwnerCallRequest = request;
                        int statusCode = failDefinitions ? 500
                            : request.contains("call-to-user") && !validOwnerCallPath ? 404 : 200;
                        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                        OutputStream output = socket.getOutputStream();
                        output.write(("HTTP/1.1 " + statusCode + (statusCode == 200 ? " OK" : " Not Found")
                            + "\r\nContent-Type: application/json\r\nContent-Length: "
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

        void answerWithSecondSessionDefinition() {
            serveSecondSessionDefinition = true;
        }

        void failNextDefinitionsRequest() {
            failNextDefinitions = true;
        }

        void answerWithDefinitionsForOtherSession() {
            definitionsForOtherSession = true;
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
