package com.termux.app.voiceconsole;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.widget.ImageButton;

import androidx.core.content.ContextCompat;

import com.termux.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class VoiceConsoleToolbarTintTest {

    private static final int RUNNING_COLOR = 0xFFFFB300;
    private static final int STOPPED_COLOR = 0xFFFFFFFF;

    private final Context mContext = RuntimeEnvironment.getApplication();

    private int tintOf(ImageButton button) {
        assertNotNull(button.getImageTintList());
        return button.getImageTintList().getDefaultColor();
    }

    @Test
    public void colorResolvesToYellowWhileRunningAndWhiteWhileStopped() {
        Object[][] cases = {
            {true, RUNNING_COLOR},
            {false, STOPPED_COLOR},
        };
        for (Object[] testCase : cases) {
            boolean consoleRunning = (Boolean) testCase[0];
            int expectedColor = (Integer) testCase[1];

            int resolvedColor = ContextCompat.getColor(mContext,
                VoiceConsoleToolbarTint.colorResourceFor(consoleRunning));

            assertEquals("running=" + consoleRunning, expectedColor, resolvedColor);
        }
    }

    @Test
    public void runningColorIsTheExistingActivityTierYellowAndDiffersFromStopped() {
        int runningColor = ContextCompat.getColor(mContext, VoiceConsoleToolbarTint.colorResourceFor(true));
        int stoppedColor = ContextCompat.getColor(mContext, VoiceConsoleToolbarTint.colorResourceFor(false));

        assertEquals(ContextCompat.getColor(mContext, R.color.session_activity_tier_yellow), runningColor);
        assertNotEquals(stoppedColor, runningColor);
    }

    @Test
    public void applyToTintsTheButtonWithTheColorOfTheRunningState() {
        Object[][] cases = {
            {true, RUNNING_COLOR},
            {false, STOPPED_COLOR},
        };
        for (Object[] testCase : cases) {
            boolean consoleRunning = (Boolean) testCase[0];
            int expectedColor = (Integer) testCase[1];
            ImageButton button = new ImageButton(mContext);

            VoiceConsoleToolbarTint.applyTo(button, consoleRunning);

            assertEquals("running=" + consoleRunning, expectedColor, tintOf(button));
        }
    }

    @Test
    public void applyToReturnsTheButtonToWhiteAfterTheConsoleStops() {
        ImageButton button = new ImageButton(mContext);

        VoiceConsoleToolbarTint.applyTo(button, true);
        assertEquals(RUNNING_COLOR, tintOf(button));
        VoiceConsoleToolbarTint.applyTo(button, false);

        assertEquals(STOPPED_COLOR, tintOf(button));
    }

    @Test
    public void applyToIsIdempotentWhileTheConsoleKeepsRunning() {
        ImageButton button = new ImageButton(mContext);

        VoiceConsoleToolbarTint.applyTo(button, true);
        VoiceConsoleToolbarTint.applyTo(button, true);

        assertEquals(RUNNING_COLOR, tintOf(button));
    }
}
