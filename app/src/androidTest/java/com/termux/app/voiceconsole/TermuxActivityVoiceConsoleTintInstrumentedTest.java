package com.termux.app.voiceconsole;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.widget.ImageButton;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.GrantPermissionRule;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(AndroidJUnit4.class)
public class TermuxActivityVoiceConsoleTintInstrumentedTest {

    private static final int RUNNING_COLOR = 0xFFFFB300;
    private static final int STOPPED_COLOR = 0xFFFFFFFF;

    @Rule
    public GrantPermissionRule recordAudioPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO);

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

    @Test
    public void micReturnsToWhiteWhenAConnectionFailureStopsTheConsoleAutomatically() throws Exception {
        TermuxAppSharedPreferences preferences =
            TermuxAppSharedPreferences.build(ApplicationProvider.getApplicationContext());
        String previousSessionDefinitionUrl = preferences.getSessionDefinitionUrl();
        CountDownLatch consoleStarted = new CountDownLatch(1);
        CountDownLatch consoleStopped = new CountDownLatch(1);
        AtomicInteger tintWhenStarted = new AtomicInteger();
        AtomicInteger tintWhenStopped = new AtomicInteger();
        TermuxActivity[] launchedActivity = new TermuxActivity[1];
        VoiceConsoleRuntime.Listener recordTintOnChange = running -> {
            (running ? tintWhenStarted : tintWhenStopped).set(tintOfVoiceConsoleButton(launchedActivity[0]));
            (running ? consoleStarted : consoleStopped).countDown();
        };
        try {
            preferences.setSessionDefinitionUrl("https://127.0.0.1:9/sessions");
            ActivityScenario<TermuxActivity> scenario = ActivityScenario.launch(TermuxActivity.class);

            scenario.onActivity(activity -> {
                launchedActivity[0] = activity;
                VoiceConsoleRuntime.addListener(recordTintOnChange);
                activity.findViewById(R.id.terminal_toolbar_voice_console_button).performClick();
            });

            assertTrue("the console never started", consoleStarted.await(10, TimeUnit.SECONDS));
            assertTrue("the connection failure never stopped the console", consoleStopped.await(60, TimeUnit.SECONDS));
            assertEquals(RUNNING_COLOR, tintWhenStarted.get());
            assertEquals(STOPPED_COLOR, tintWhenStopped.get());
            assertFalse(VoiceConsoleRuntime.isRunning());
        } finally {
            VoiceConsoleRuntime.removeListener(recordTintOnChange);
            preferences.setSessionDefinitionUrl(previousSessionDefinitionUrl);
        }
    }
}
