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
import java.util.concurrent.atomic.AtomicLong;

@RunWith(RobolectricTestRunner.class)
public class RepeatingMainThreadTickTest {

    @Test
    public void startSchedulesAfterIntervalAndNotBefore() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(100L, actionCount::incrementAndGet);

        tick.start();

        Assert.assertTrue(tick.isScheduled());
        runFor(99L);
        Assert.assertEquals(0, actionCount.get());
        runFor(1L);
        Assert.assertEquals(1, actionCount.get());
    }

    @Test
    public void tickRunsActionAndReschedules() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(100L, actionCount::incrementAndGet);

        tick.start();
        runFor(100L);

        Assert.assertEquals(1, actionCount.get());
        Assert.assertTrue(tick.isScheduled());
        runFor(100L);
        Assert.assertEquals(2, actionCount.get());
    }

    @Test
    public void throwingActionIsLoggedNotPropagatedAndNextTickRuns() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(100L, () -> {
            actionCount.incrementAndGet();
            throw new RuntimeException("tick failed");
        });

        tick.start();
        runFor(200L);

        Assert.assertEquals(2, actionCount.get());
        Assert.assertTrue(tick.isScheduled());
    }

    @Test
    public void errorFromActionStillSchedulesAndNextTickRuns() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(100L, () -> {
            if (actionCount.incrementAndGet() == 1) throw new AssertionError("tick failed");
        });

        tick.start();
        try {
            runFor(100L);
        } catch (AssertionError ignored) {
        }

        Assert.assertTrue(tick.isScheduled());
        runFor(100L);
        Assert.assertEquals(2, actionCount.get());
        Assert.assertTrue(tick.isScheduled());
    }

    @Test
    public void startFromActionLeavesOnePendingTick() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick[] tickHolder = new RepeatingMainThreadTick[1];
        tickHolder[0] = tick(100L, () -> {
            actionCount.incrementAndGet();
            if (actionCount.get() == 1) tickHolder[0].start();
        });

        tickHolder[0].start();
        runFor(100L);
        Assert.assertEquals(1, actionCount.get());
        Assert.assertTrue(tickHolder[0].isScheduled());
        runFor(100L);
        Assert.assertEquals(2, actionCount.get());
        Assert.assertTrue(tickHolder[0].isScheduled());
    }

    @Test
    public void nonPositiveIntervalDoesNotScheduleAndIntervalSupplierIsReread() {
        AtomicLong intervalMillis = new AtomicLong();
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(intervalMillis, actionCount::incrementAndGet);

        tick.start();
        Assert.assertFalse(tick.isScheduled());
        intervalMillis.set(100L);
        tick.start();
        runFor(100L);
        Assert.assertEquals(1, actionCount.get());
        Assert.assertTrue(tick.isScheduled());
        intervalMillis.set(0L);
        runFor(100L);
        Assert.assertEquals(2, actionCount.get());
        Assert.assertFalse(tick.isScheduled());
    }

    @Test
    public void stopCancelsPendingTick() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(100L, actionCount::incrementAndGet);

        tick.start();
        tick.stop();
        runFor(100L);

        Assert.assertEquals(0, actionCount.get());
        Assert.assertFalse(tick.isScheduled());
    }

    @Test
    public void stopFromActionPreventsRescheduling() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick[] tickHolder = new RepeatingMainThreadTick[1];
        tickHolder[0] = tick(100L, () -> {
            actionCount.incrementAndGet();
            tickHolder[0].stop();
        });

        tickHolder[0].start();
        runFor(200L);

        Assert.assertEquals(1, actionCount.get());
        Assert.assertFalse(tickHolder[0].isScheduled());
    }

    @Test
    public void startTwiceDoesNotDoublePost() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(100L, actionCount::incrementAndGet);

        tick.start();
        tick.start();
        runFor(100L);

        Assert.assertEquals(1, actionCount.get());
        Assert.assertTrue(tick.isScheduled());
    }

    @Test
    public void startAndRunNowSchedulesBeforeImmediateAction() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick[] tickHolder = new RepeatingMainThreadTick[1];
        tickHolder[0] = tick(100L, () -> {
            actionCount.incrementAndGet();
            throw new RuntimeException("immediate tick failed");
        });

        tickHolder[0].startAndRunNow();

        Assert.assertEquals(1, actionCount.get());
        Assert.assertTrue(tickHolder[0].isScheduled());
        runFor(100L);
        Assert.assertEquals(2, actionCount.get());
    }

    @Test
    public void lateTickLeavesNextTickScheduled() {
        AtomicInteger actionCount = new AtomicInteger();
        RepeatingMainThreadTick tick = tick(100L, actionCount::incrementAndGet);

        tick.start();
        runFor(300L);

        Assert.assertEquals(3, actionCount.get());
        Assert.assertTrue(tick.isScheduled());
    }

    private static RepeatingMainThreadTick tick(long intervalMillis, Runnable action) {
        return tick(new AtomicLong(intervalMillis), action);
    }

    private static RepeatingMainThreadTick tick(AtomicLong intervalMillis, Runnable action) {
        return new RepeatingMainThreadTick(
            new Handler(Looper.getMainLooper()), intervalMillis::get, action, "RepeatingMainThreadTickTest");
    }

    private static void runFor(long durationMillis) {
        shadowOf(Looper.getMainLooper()).idleFor(durationMillis, TimeUnit.MILLISECONDS);
    }
}
