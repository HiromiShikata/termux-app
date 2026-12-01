package com.termux.app.voiceconsole;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.widget.ImageButton;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.termux.R;
import com.termux.app.TermuxActivity;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TermuxActivityVoiceConsoleTintInstrumentedTest {

    private static final int RUNNING_COLOR = 0xFFFFB300;
    private static final int STOPPED_COLOR = 0xFFFFFFFF;

    private static final LiveVoiceConnection IDLE_CONNECTION = new LiveVoiceConnection() {
        @Override
        public void sendEvent(String eventJson) {
        }

        @Override
        public void close() {
        }
    };

    @After
    public void stopTheConsole() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(VoiceConsoleRuntime::stop);
    }

    private static VoiceConsoleController newController() {
        return new VoiceConsoleController(
            new VoiceConsoleEndpoint("https://console.example.com/api/live/sessions", "test-token"),
            (endpoint, connectionListener) -> IDLE_CONNECTION,
            reason -> { });
    }

    private static int tintOfVoiceConsoleButton(TermuxActivity activity) {
        ImageButton button = activity.findViewById(R.id.terminal_toolbar_voice_console_button);
        assertNotNull(button);
        assertNotNull(button.getImageTintList());
        return button.getImageTintList().getDefaultColor();
    }

    @Test
    public void micIsWhiteWhileTheConsoleIsStopped() {
        ActivityScenario<TermuxActivity> scenario = ActivityScenario.launch(TermuxActivity.class);

        scenario.onActivity(activity -> assertEquals(STOPPED_COLOR, tintOfVoiceConsoleButton(activity)));
    }

    @Test
    public void micTurnsYellowWhenTheConsoleStartsAndWhiteWhenItStops() {
        ActivityScenario<TermuxActivity> scenario = ActivityScenario.launch(TermuxActivity.class);

        scenario.onActivity(activity -> {
            VoiceConsoleRuntime.start(newController());
            assertEquals(RUNNING_COLOR, tintOfVoiceConsoleButton(activity));

            VoiceConsoleRuntime.stop();
            assertEquals(STOPPED_COLOR, tintOfVoiceConsoleButton(activity));
        });
    }

    @Test
    public void micIsYellowWhenTheActivityIsCreatedWhileTheConsoleIsAlreadyRunning() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> VoiceConsoleRuntime.start(newController()));

        ActivityScenario<TermuxActivity> scenario = ActivityScenario.launch(TermuxActivity.class);

        scenario.onActivity(activity -> assertEquals(RUNNING_COLOR, tintOfVoiceConsoleButton(activity)));
    }
}
