package com.termux.app.sessiondefinition;

import static org.robolectric.Shadows.shadowOf;

import android.os.Handler;
import android.os.Looper;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
public class SessionReconnectSchedulerSelfHealingTest {

    @Test
    public void throwingReconnectActionDoesNotKillTheTickChain() {
        AtomicInteger reconnectCount = new AtomicInteger();
        SessionReconnectScheduler scheduler = new SessionReconnectScheduler(handler(), () -> {
            if (reconnectCount.incrementAndGet() == 1) {
                throw new RuntimeException("reconnect failed");
            }
        });

        scheduler.start(1);
        runFor(120_000L);

        Assert.assertEquals(2, reconnectCount.get());
        Assert.assertTrue(scheduler.isScheduled());
    }

    @Test
    public void lateTickLeavesTheNextCycleScheduled() {
        AtomicInteger reconnectCount = new AtomicInteger();
        SessionReconnectScheduler scheduler = new SessionReconnectScheduler(
            handler(), reconnectCount::incrementAndGet);

        scheduler.start(1);
        runFor(180_000L);

        Assert.assertEquals(3, reconnectCount.get());
        Assert.assertTrue(scheduler.isScheduled());
    }

    @Test
    public void stopCalledFromReconnectActionPreventsFurtherTicks() {
        AtomicInteger reconnectCount = new AtomicInteger();
        SessionReconnectScheduler[] schedulerHolder = new SessionReconnectScheduler[1];
        schedulerHolder[0] = new SessionReconnectScheduler(handler(), () -> {
            reconnectCount.incrementAndGet();
            schedulerHolder[0].stop();
        });

        schedulerHolder[0].start(1);
        runFor(120_000L);

        Assert.assertEquals(1, reconnectCount.get());
        Assert.assertFalse(schedulerHolder[0].isScheduled());
    }

    @Test
    public void reconnectActionThrowingOnEveryTickKeepsTheChainAlive() {
        AtomicInteger reconnectCount = new AtomicInteger();
        SessionReconnectScheduler scheduler = new SessionReconnectScheduler(handler(), () -> {
            reconnectCount.incrementAndGet();
            throw new RuntimeException("reconnect failed");
        });

        scheduler.start(1);
        runFor(180_000L);

        Assert.assertEquals(3, reconnectCount.get());
        Assert.assertTrue(scheduler.isScheduled());
    }

    private static void runFor(long durationMillis) {
        try {
            shadowOf(Looper.getMainLooper()).idleFor(durationMillis, TimeUnit.MILLISECONDS);
        } catch (RuntimeException ignored) {
        }
    }

    private static Handler handler() {
        return new Handler(Looper.getMainLooper());
    }
}
