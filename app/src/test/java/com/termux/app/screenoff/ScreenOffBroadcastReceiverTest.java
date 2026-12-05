package com.termux.app.screenoff;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowLog;

@RunWith(RobolectricTestRunner.class)
public class ScreenOffBroadcastReceiverTest {

    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        ShadowLog.clear();
    }

    @Test
    public void screenOffSubmitsSenderWorkToTheExecutorAndOtherActionsDoNothing() {
        RecordingSender sender = new RecordingSender();
        RecordingExecutor executor = new RecordingExecutor();
        ScreenOffBroadcastReceiver receiver = new ScreenOffBroadcastReceiver(sender, executor);

        receiver.onReceive(context, new Intent(Intent.ACTION_SCREEN_ON));
        assertEquals(0, executor.tasks.size());
        receiver.onReceive(context, new Intent(Intent.ACTION_SCREEN_OFF));
        assertEquals(1, executor.tasks.size());
        assertEquals(0, sender.callCount);

        executor.runNext();
        assertEquals(1, sender.callCount);
        assertTrue(sender.receivedEpochMillis > 0L);
    }

    @Test
    public void suppliedExecutorKeepsWorkOffTheCallingThread() throws Exception {
        RecordingSender sender = new RecordingSender();
        ThreadExecutor executor = new ThreadExecutor();
        ScreenOffBroadcastReceiver receiver = new ScreenOffBroadcastReceiver(sender, executor);

        long callingThread = Thread.currentThread().getId();
        receiver.onReceive(context, new Intent(Intent.ACTION_SCREEN_OFF));

        assertEquals(0, sender.callCount);
        assertTrue(sender.completed.await(5, TimeUnit.SECONDS));
        executor.join();
        assertEquals(1, sender.callCount);
        assertFalse(callingThread == sender.receivingThread);
    }

    @Test
    public void senderFailureIsLoggedAndNotThrownOrSilenced() {
        RecordingSender sender = new RecordingSender();
        sender.failure = new IOException("send failed");
        RecordingExecutor executor = new RecordingExecutor();
        ScreenOffBroadcastReceiver receiver = new ScreenOffBroadcastReceiver(sender, executor);

        receiver.onReceive(context, new Intent(Intent.ACTION_SCREEN_OFF));
        executor.runNext();

        boolean logged = false;
        for (ShadowLog.LogItem item : ShadowLog.getLogs()) {
            if (item.tag != null && item.tag.endsWith("ScreenOffBroadcastReceiver")
                && item.msg != null && item.msg.contains("send failed")) {
                logged = true;
            }
        }
        assertTrue(logged);
    }

    @Test
    public void unexpectedSenderRuntimeFailureIsLoggedAndNotLost() {
        RecordingSender sender = new RecordingSender();
        sender.runtimeFailure = new IllegalStateException("unexpected failure");
        RecordingExecutor executor = new RecordingExecutor();
        ScreenOffBroadcastReceiver receiver = new ScreenOffBroadcastReceiver(sender, executor);

        receiver.onReceive(context, new Intent(Intent.ACTION_SCREEN_OFF));
        executor.runNext();

        boolean logged = false;
        for (ShadowLog.LogItem item : ShadowLog.getLogs()) {
            if (item.tag != null && item.tag.endsWith("ScreenOffBroadcastReceiver")
                && item.msg != null && item.msg.contains("unexpected failure")) {
                logged = true;
            }
        }
        assertTrue(logged);
    }

    @Test
    public void registerAndUnregisterManageTheDynamicScreenOffReceiver() {
        RecordingSender sender = new RecordingSender();
        RecordingExecutor executor = new RecordingExecutor();
        ShadowApplication shadowApplication = Shadows.shadowOf((Application) context);

        ScreenOffBroadcastReceiver receiver = ScreenOffBroadcastReceiver.register(context, sender, executor);

        boolean registered = false;
        for (ShadowApplication.Wrapper wrapper : shadowApplication.getRegisteredReceivers()) {
            if (wrapper.broadcastReceiver == receiver) {
                registered = true;
                IntentFilter filter = wrapper.intentFilter;
                assertTrue(filter.hasAction(Intent.ACTION_SCREEN_OFF));
            }
        }
        assertTrue(registered);

        ScreenOffBroadcastReceiver.unregister(context, receiver);

        for (ShadowApplication.Wrapper wrapper : shadowApplication.getRegisteredReceivers()) {
            assertFalse(wrapper.broadcastReceiver == receiver);
        }
    }

    private static final class RecordingExecutor implements Executor {
        private final Deque<Runnable> tasks = new ArrayDeque<>();

        @Override
        public void execute(Runnable command) {
            tasks.add(command);
        }

        private void runNext() {
            tasks.removeFirst().run();
        }
    }

    private static final class ThreadExecutor implements Executor {
        private Thread thread;

        @Override
        public void execute(Runnable command) {
            thread = new Thread(command);
            thread.start();
        }

        private void join() throws InterruptedException {
            thread.join(5000L);
            assertFalse(thread.isAlive());
        }
    }

    private static final class RecordingSender extends ScreenOffEventSender {
        private int callCount;
        private long receivedEpochMillis;
        private long receivingThread;
        private IOException failure;
        private RuntimeException runtimeFailure;
        private final CountDownLatch completed = new CountDownLatch(1);

        private RecordingSender() {
            super(null, () -> null);
        }

        @Override
        public void send(long epochMillis) throws IOException {
            callCount++;
            receivedEpochMillis = epochMillis;
            receivingThread = Thread.currentThread().getId();
            try {
                if (failure != null) throw failure;
                if (runtimeFailure != null) throw runtimeFailure;
            } finally {
                completed.countDown();
            }
        }
    }
}
