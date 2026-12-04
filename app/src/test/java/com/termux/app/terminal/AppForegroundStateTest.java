package com.termux.app.terminal;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class AppForegroundStateTest {

    @Before
    public void setUp() {
        AppForegroundState.resetForTesting();
    }

    @After
    public void tearDown() {
        AppForegroundState.resetForTesting();
    }

    @Test
    public void initiallyIsNotInForeground() {
        Assert.assertFalse(AppForegroundState.isInForeground());
    }

    @Test
    public void startingAnActivityEntersForeground() {
        AppForegroundState.onActivityStarted();

        Assert.assertTrue(AppForegroundState.isInForeground());
    }

    @Test
    public void overlappingActivitiesKeepTheAppInForeground() {
        AppForegroundState.onActivityStarted();
        AppForegroundState.onActivityStarted();
        AppForegroundState.onActivityStopped();

        Assert.assertTrue(AppForegroundState.isInForeground());
    }

    @Test
    public void stoppingTheOnlyActivityLeavesForeground() {
        AppForegroundState.onActivityStarted();
        AppForegroundState.onActivityStopped();

        Assert.assertFalse(AppForegroundState.isInForeground());
    }

    @Test
    public void extraStopsDoNotMakeTheActivityCountNegative() {
        AppForegroundState.onActivityStopped();
        AppForegroundState.onActivityStopped();
        AppForegroundState.onActivityStarted();

        Assert.assertTrue(AppForegroundState.isInForeground());
    }
}
