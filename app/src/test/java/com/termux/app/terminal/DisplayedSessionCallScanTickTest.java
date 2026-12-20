package com.termux.app.terminal;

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
public class DisplayedSessionCallScanTickTest {

    @Test
    public void startRunsRefreshImmediatelyAndSchedulesNextTick() {
        AtomicInteger refreshCount = new AtomicInteger();
        DisplayedSessionCallScanTick tick = tick(100L, refreshCount::incrementAndGet);

        tick.start();

        Assert.assertEquals(1, refreshCount.get());
        Assert.assertTrue(tick.isScheduled());
        runFor(99L);
        Assert.assertEquals(1, refreshCount.get());
        runFor(1L);
        Assert.assertEquals(2, refreshCount.get());
    }

    @Test
    public void theScanKeepsRunningEveryIntervalWithNoActivityInvolved() {
        AtomicInteger refreshCount = new AtomicInteger();
        Runnable refreshAction = refreshCount::incrementAndGet;
        DisplayedSessionCallScanTick tick = new DisplayedSessionCallScanTick(
            new Handler(Looper.getMainLooper()), () -> 100L, refreshAction,
            "DisplayedSessionCallScanTickTest");

        tick.start();
        shadowOf(Looper.getMainLooper()).idleFor(300L, TimeUnit.MILLISECONDS);

        Assert.assertEquals(4, refreshCount.get());
    }

    @Test
    public void immediateRefreshRuntimeExceptionLeavesNextTickScheduled() {
        AtomicInteger refreshCount = new AtomicInteger();
        DisplayedSessionCallScanTick tick = tick(100L, () -> {
            if (refreshCount.incrementAndGet() == 1) throw new RuntimeException("refresh failed");
        });

        tick.start();

        Assert.assertEquals(1, refreshCount.get());
        Assert.assertTrue(tick.isScheduled());
        runFor(100L);
        Assert.assertEquals(2, refreshCount.get());
        Assert.assertTrue(tick.isScheduled());
    }

    @Test
    public void refreshRuntimeExceptionOnEveryTickKeepsRunning() {
        AtomicInteger refreshCount = new AtomicInteger();
        DisplayedSessionCallScanTick tick = tick(100L, () -> {
            refreshCount.incrementAndGet();
            throw new RuntimeException("refresh failed");
        });

        tick.start();
        runFor(300L);

        Assert.assertEquals(4, refreshCount.get());
        Assert.assertTrue(tick.isScheduled());
    }

    @Test
    public void stopCancelsPendingTick() {
        AtomicInteger refreshCount = new AtomicInteger();
        DisplayedSessionCallScanTick tick = tick(100L, refreshCount::incrementAndGet);

        tick.start();
        tick.stop();
        runFor(100L);

        Assert.assertEquals(1, refreshCount.get());
        Assert.assertFalse(tick.isScheduled());
    }

    @Test
    public void nonPositiveIntervalRunsImmediateRefreshWithoutScheduling() {
        AtomicLong intervalMillis = new AtomicLong();
        AtomicInteger refreshCount = new AtomicInteger();
        DisplayedSessionCallScanTick tick = tick(intervalMillis, refreshCount::incrementAndGet);

        tick.start();

        Assert.assertEquals(1, refreshCount.get());
        Assert.assertFalse(tick.isScheduled());
        runFor(100L);
        Assert.assertEquals(1, refreshCount.get());
    }

    private static DisplayedSessionCallScanTick tick(long intervalMillis, Runnable refreshAction) {
        return tick(new AtomicLong(intervalMillis), refreshAction);
    }

    private static DisplayedSessionCallScanTick tick(AtomicLong intervalMillis, Runnable refreshAction) {
        return new DisplayedSessionCallScanTick(
            new Handler(Looper.getMainLooper()), intervalMillis::get, refreshAction,
            "DisplayedSessionCallScanTickTest");
    }

    private static void runFor(long durationMillis) {
        shadowOf(Looper.getMainLooper()).idleFor(durationMillis, TimeUnit.MILLISECONDS);
    }
}
