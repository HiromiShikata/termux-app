package com.termux.app.activities;

import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.view.View;

import com.termux.R;
import com.termux.app.sessiondefinition.SessionDefinitionUrlValidator;
import com.termux.app.sessiondefinition.SessionDefinitionUrlProbeResult;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants;

import org.junit.Assert;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionConfigActivityTest {

    private SessionDefinitionUrlValidator originalUrlValidator;
    private Executor originalProbeExecutor;

    @Before
    public void installSynchronousAcceptingUrlValidator() {
        originalUrlValidator = SessionDefinitionConfigActivity.urlValidator;
        originalProbeExecutor = SessionDefinitionConfigActivity.probeExecutor;
        SessionDefinitionConfigActivity.urlValidator = url -> SessionDefinitionUrlProbeResult.accepted();
        SessionDefinitionConfigActivity.probeExecutor = Runnable::run;
    }

    @After
    public void restoreUrlValidatorAndProbeExecutor() {
        SessionDefinitionConfigActivity.urlValidator = originalUrlValidator;
        SessionDefinitionConfigActivity.probeExecutor = originalProbeExecutor;
    }

    @Test
    public void sessionDefinitionUrlKeyIsStable() {
        Assert.assertEquals("session_definition_url", TermuxPreferenceConstants.TERMUX_APP.KEY_SESSION_DEFINITION_URL);
    }

    @Test
    public void sessionDefinitionUrlDefaultValueIsEmpty() {
        Assert.assertEquals("", TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_URL);
    }

    @Test
    public void saveButtonPersistsUrlToPreferences() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();

        EditText input = activity.findViewById(R.id.session_definition_url_input);
        input.setText("https://example.test/base/index.json");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals("https://example.test/base/index.json", prefs.getSessionDefinitionUrl());
    }

    @Test
    public void saveButtonTrimsUrlBeforePersisting() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();

        EditText input = activity.findViewById(R.id.session_definition_url_input);
        input.setText("  https://example.test/base/index.json  ");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals("https://example.test/base/index.json", prefs.getSessionDefinitionUrl());
    }

    @Test
    public void rejectedHttp401KeepsStoredSettingsAndShowsReason() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("https://example.test/stored/index.json");
        setupPrefs.setSessionDefinitionReloadIntervalMinutes(11);
        setupPrefs.setSessionDefinitionMaxSessions(41);
        setupPrefs.setRemoveGithubSessionsNotInList(false);
        SessionDefinitionConfigActivity.urlValidator = url -> SessionDefinitionUrlProbeResult.rejected("HTTP 401");

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        ((EditText) activity.findViewById(R.id.session_definition_url_input)).setText(
            "https://example.test/rejected/index.json");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals("https://example.test/stored/index.json", prefs.getSessionDefinitionUrl());
        Assert.assertEquals(11, prefs.getSessionDefinitionReloadIntervalMinutes());
        Assert.assertEquals(41, prefs.getSessionDefinitionMaxSessions());
        Assert.assertFalse(prefs.shouldRemoveGithubSessionsNotInList());
        Assert.assertFalse(activity.isFinishing());
        TextView status = activity.findViewById(R.id.session_definition_config_status);
        Assert.assertEquals(View.VISIBLE, status.getVisibility());
        Assert.assertTrue(status.getText().toString().startsWith("Not saved."));
        Assert.assertTrue(status.getText().toString().contains("HTTP 401"));
        Assert.assertTrue(activity.findViewById(R.id.session_definition_config_save_button).isEnabled());
        Assert.assertEquals(View.GONE,
            ((ProgressBar) activity.findViewById(R.id.session_definition_config_progress)).getVisibility());
    }

    @Test
    public void acceptedUrlPersistsUrlAndIntervalAndFinishes() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("https://example.test/stored/index.json");

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        ((EditText) activity.findViewById(R.id.session_definition_url_input)).setText(
            "https://example.test/accepted/index.json");
        ((EditText) activity.findViewById(R.id.session_definition_reload_interval_input)).setText("19");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals("https://example.test/accepted/index.json", prefs.getSessionDefinitionUrl());
        Assert.assertEquals(19, prefs.getSessionDefinitionReloadIntervalMinutes());
        Assert.assertTrue(activity.isFinishing());
    }

    @Test
    public void networkErrorRejectionKeepsStoredUrl() {
        assertRejectedUrlKeepsStoredUrl("Network error: UnknownHostException: example.test");
    }

    @Test
    public void parseErrorRejectionKeepsStoredUrl() {
        assertRejectedUrlKeepsStoredUrl("Invalid session definition: not json");
    }

    @Test
    public void unchangedUrlDoesNotCallValidator() {
        AtomicInteger validatorCalls = new AtomicInteger();
        SessionDefinitionConfigActivity.urlValidator = url -> {
            validatorCalls.incrementAndGet();
            return SessionDefinitionUrlProbeResult.rejected("unexpected");
        };
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("https://example.test/stored/index.json");

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        Assert.assertEquals(0, validatorCalls.get());
    }

    @Test
    public void surroundingWhitespaceDoesNotMakeUrlChanged() {
        AtomicInteger validatorCalls = new AtomicInteger();
        SessionDefinitionConfigActivity.urlValidator = url -> {
            validatorCalls.incrementAndGet();
            return SessionDefinitionUrlProbeResult.rejected("unexpected");
        };
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("https://example.test/stored/index.json");

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        ((EditText) activity.findViewById(R.id.session_definition_url_input)).setText(
            "  https://example.test/stored/index.json  ");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        Assert.assertEquals(0, validatorCalls.get());
    }

    private void assertRejectedUrlKeepsStoredUrl(String failureDescription) {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("https://example.test/stored/index.json");
        SessionDefinitionConfigActivity.urlValidator = url ->
            SessionDefinitionUrlProbeResult.rejected(failureDescription);

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        ((EditText) activity.findViewById(R.id.session_definition_url_input)).setText(
            "https://example.test/rejected/index.json");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals("https://example.test/stored/index.json", prefs.getSessionDefinitionUrl());
    }

    @Test
    public void saveButtonWithUnchangedUrlPersistsOtherSettingsAndFinishes() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("https://example.test/stored/index.json");

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        ((EditText) activity.findViewById(R.id.session_definition_reload_interval_input)).setText("17");
        ((EditText) activity.findViewById(R.id.session_definition_max_sessions_input)).setText("48");
        ((CheckBox) activity.findViewById(
            R.id.session_definition_remove_github_sessions_not_in_list_checkbox)).setChecked(false);
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals("https://example.test/stored/index.json", prefs.getSessionDefinitionUrl());
        Assert.assertEquals(17, prefs.getSessionDefinitionReloadIntervalMinutes());
        Assert.assertEquals(48, prefs.getSessionDefinitionMaxSessions());
        Assert.assertFalse(prefs.shouldRemoveGithubSessionsNotInList());
        Assert.assertTrue(activity.isFinishing());
    }

    @Test
    public void changedEmptyUrlIsRejectedAndKeepsStoredUrl() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("https://example.test/stored/index.json");
        AtomicInteger validatorCalls = new AtomicInteger();
        SessionDefinitionConfigActivity.urlValidator = url -> {
            validatorCalls.incrementAndGet();
            Assert.assertEquals("", url);
            return SessionDefinitionUrlProbeResult.rejected("Empty URL");
        };

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        ((EditText) activity.findViewById(R.id.session_definition_url_input)).setText("");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals(1, validatorCalls.get());
        Assert.assertEquals("https://example.test/stored/index.json", prefs.getSessionDefinitionUrl());
        Assert.assertFalse(activity.isFinishing());
        TextView status = activity.findViewById(R.id.session_definition_config_status);
        Assert.assertTrue(status.getText().toString().startsWith("Not saved."));
        Assert.assertTrue(status.getText().toString().contains("Empty URL"));
    }

    @Test
    public void unchangedEmptyUrlPersistsIntervalWithoutCallingValidator() {
        AtomicInteger validatorCalls = new AtomicInteger();
        SessionDefinitionConfigActivity.urlValidator = url -> {
            validatorCalls.incrementAndGet();
            return SessionDefinitionUrlProbeResult.rejected("unexpected");
        };
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences setupPrefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(setupPrefs);
        setupPrefs.setSessionDefinitionUrl("");

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        ((EditText) activity.findViewById(R.id.session_definition_url_input)).setText("");
        ((EditText) activity.findViewById(R.id.session_definition_reload_interval_input)).setText("17");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals(0, validatorCalls.get());
        Assert.assertEquals("", prefs.getSessionDefinitionUrl());
        Assert.assertEquals(17, prefs.getSessionDefinitionReloadIntervalMinutes());
        Assert.assertTrue(activity.isFinishing());
    }

    @Test
    public void onCreateLoadsStoredUrlIntoEditText() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(prefs);
        prefs.setSessionDefinitionUrl("https://example.test/stored/index.json");

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        EditText input = activity.findViewById(R.id.session_definition_url_input);
        Assert.assertEquals("https://example.test/stored/index.json", input.getText().toString());
    }

    @Test
    public void reloadIntervalKeyIsStable() {
        Assert.assertEquals("session_definition_reload_interval_minutes",
            TermuxPreferenceConstants.TERMUX_APP.KEY_SESSION_DEFINITION_RELOAD_INTERVAL_MINUTES);
    }

    @Test
    public void reloadIntervalDefaultValueIsZero() {
        Assert.assertEquals(0,
            TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_RELOAD_INTERVAL_MINUTES);
    }

    @Test
    public void reloadIntervalGetReturnsDefaultWhenUnset() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals(0, prefs.getSessionDefinitionReloadIntervalMinutes());
    }

    @Test
    public void reloadIntervalSetThenGetRoundTrips() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        prefs.setSessionDefinitionReloadIntervalMinutes(15);
        Assert.assertEquals(15, prefs.getSessionDefinitionReloadIntervalMinutes());
    }

    @Test
    public void reloadIntervalNegativeIsClampedToZeroOnSet() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        prefs.setSessionDefinitionReloadIntervalMinutes(-5);
        Assert.assertEquals(0, prefs.getSessionDefinitionReloadIntervalMinutes());
    }

    @Test
    public void saveButtonPersistsReloadIntervalToPreferences() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();

        EditText intervalInput = activity.findViewById(R.id.session_definition_reload_interval_input);
        intervalInput.setText("10");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals(10, prefs.getSessionDefinitionReloadIntervalMinutes());
    }

    @Test
    public void onCreateLoadsStoredReloadIntervalIntoEditText() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(prefs);
        prefs.setSessionDefinitionReloadIntervalMinutes(7);

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        EditText intervalInput = activity.findViewById(R.id.session_definition_reload_interval_input);
        Assert.assertEquals("7", intervalInput.getText().toString());
    }

    @Test
    public void parseReloadIntervalMinutesHandlesBlankAndInvalidAsZero() {
        Assert.assertEquals(0, SessionDefinitionConfigActivity.parseReloadIntervalMinutes(""));
        Assert.assertEquals(0, SessionDefinitionConfigActivity.parseReloadIntervalMinutes("   "));
        Assert.assertEquals(0, SessionDefinitionConfigActivity.parseReloadIntervalMinutes("abc"));
        Assert.assertEquals(0, SessionDefinitionConfigActivity.parseReloadIntervalMinutes(null));
        Assert.assertEquals(0, SessionDefinitionConfigActivity.parseReloadIntervalMinutes("-3"));
    }

    @Test
    public void parseReloadIntervalMinutesParsesValidNumber() {
        Assert.assertEquals(12, SessionDefinitionConfigActivity.parseReloadIntervalMinutes("12"));
        Assert.assertEquals(3, SessionDefinitionConfigActivity.parseReloadIntervalMinutes("  3  "));
    }

    @Test
    public void parseReloadIntervalMinutesPreservesCurrentOutputs() {
        List<String[]> cases = Arrays.asList(
            new String[] {"12", "12"},
            new String[] {"  3  ", "3"},
            new String[] {"-3", "0"},
            new String[] {"abc", "0"},
            new String[] {"", "0"},
            new String[] {"   ", "0"},
            new String[] {null, "0"}
        );
        for (String[] testCase : cases) {
            Assert.assertEquals(Integer.parseInt(testCase[1]),
                SessionDefinitionConfigActivity.parseReloadIntervalMinutes(testCase[0]));
        }
    }

    @Test
    public void maxSessionsKeyIsStable() {
        Assert.assertEquals("session_definition_max_sessions",
            TermuxPreferenceConstants.TERMUX_APP.KEY_SESSION_DEFINITION_MAX_SESSIONS);
    }

    @Test
    public void maxSessionsDefaultValueIsThirtyTwo() {
        Assert.assertEquals(32,
            TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS);
    }

    @Test
    public void maxSessionsGetReturnsDefaultWhenUnset() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals(
            TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS,
            prefs.getSessionDefinitionMaxSessions());
    }

    @Test
    public void maxSessionsSetThenGetRoundTrips() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        prefs.setSessionDefinitionMaxSessions(64);
        Assert.assertEquals(64, prefs.getSessionDefinitionMaxSessions());
    }

    @Test
    public void maxSessionsBelowMinimumIsClampedToOneOnSet() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        prefs.setSessionDefinitionMaxSessions(0);
        Assert.assertEquals(1, prefs.getSessionDefinitionMaxSessions());
    }

    @Test
    public void saveButtonPersistsMaxSessionsToPreferences() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();

        EditText maxSessionsInput = activity.findViewById(R.id.session_definition_max_sessions_input);
        maxSessionsInput.setText("48");
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertEquals(48, prefs.getSessionDefinitionMaxSessions());
    }

    @Test
    public void onCreateLoadsStoredMaxSessionsIntoEditText() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(prefs);
        prefs.setSessionDefinitionMaxSessions(20);

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        EditText maxSessionsInput = activity.findViewById(R.id.session_definition_max_sessions_input);
        Assert.assertEquals("20", maxSessionsInput.getText().toString());
    }

    @Test
    public void parseMaxSessionsHandlesBlankAndInvalidAsDefault() {
        int defaultMaxSessions =
            TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS;
        Assert.assertEquals(defaultMaxSessions, SessionDefinitionConfigActivity.parseMaxSessions(""));
        Assert.assertEquals(defaultMaxSessions, SessionDefinitionConfigActivity.parseMaxSessions("   "));
        Assert.assertEquals(defaultMaxSessions, SessionDefinitionConfigActivity.parseMaxSessions("abc"));
        Assert.assertEquals(defaultMaxSessions, SessionDefinitionConfigActivity.parseMaxSessions(null));
    }

    @Test
    public void parseMaxSessionsClampsBelowMinimumToOne() {
        Assert.assertEquals(1, SessionDefinitionConfigActivity.parseMaxSessions("0"));
        Assert.assertEquals(1, SessionDefinitionConfigActivity.parseMaxSessions("-7"));
    }

    @Test
    public void parseMaxSessionsParsesValidNumber() {
        Assert.assertEquals(50, SessionDefinitionConfigActivity.parseMaxSessions("50"));
        Assert.assertEquals(8, SessionDefinitionConfigActivity.parseMaxSessions("  8  "));
    }

    @Test
    public void parseMaxSessionsPreservesCurrentOutputs() {
        int defaultMaxSessions =
            TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS;
        List<String[]> cases = Arrays.asList(
            new String[] {"50", "50"},
            new String[] {"  8  ", "8"},
            new String[] {"0", "1"},
            new String[] {"-7", "1"},
            new String[] {"abc", String.valueOf(defaultMaxSessions)},
            new String[] {"", String.valueOf(defaultMaxSessions)},
            new String[] {"   ", String.valueOf(defaultMaxSessions)},
            new String[] {null, String.valueOf(defaultMaxSessions)}
        );
        for (String[] testCase : cases) {
            Assert.assertEquals(Integer.parseInt(testCase[1]),
                SessionDefinitionConfigActivity.parseMaxSessions(testCase[0]));
        }
    }

    @Test
    public void removeGithubSessionsNotInListKeyIsStable() {
        Assert.assertEquals("session_definition_remove_github_sessions_not_in_list",
            TermuxPreferenceConstants.TERMUX_APP.KEY_SESSION_DEFINITION_REMOVE_GITHUB_SESSIONS_NOT_IN_LIST);
    }

    @Test
    public void removeGithubSessionsNotInListDefaultValueIsTrue() {
        Assert.assertTrue(
            TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_REMOVE_GITHUB_SESSIONS_NOT_IN_LIST);
    }

    @Test
    public void removeGithubSessionsNotInListGetReturnsTrueWhenUnset() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertTrue(prefs.shouldRemoveGithubSessionsNotInList());
    }

    @Test
    public void removeGithubSessionsNotInListSetThenGetRoundTrips() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        prefs.setRemoveGithubSessionsNotInList(false);
        Assert.assertFalse(prefs.shouldRemoveGithubSessionsNotInList());
        prefs.setRemoveGithubSessionsNotInList(true);
        Assert.assertTrue(prefs.shouldRemoveGithubSessionsNotInList());
    }

    @Test
    public void onCreateLoadsStoredRemoveGithubSessionsNotInListIntoCheckbox() {
        SessionDefinitionConfigActivity setupActivity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(setupActivity, true);
        Assert.assertNotNull(prefs);
        prefs.setRemoveGithubSessionsNotInList(false);

        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();
        CheckBox checkbox = activity.findViewById(
            R.id.session_definition_remove_github_sessions_not_in_list_checkbox);
        Assert.assertFalse(checkbox.isChecked());
    }

    @Test
    public void saveButtonPersistsRemoveGithubSessionsNotInListToPreferences() {
        SessionDefinitionConfigActivity activity = Robolectric.buildActivity(SessionDefinitionConfigActivity.class)
            .create().start().resume().get();

        CheckBox checkbox = activity.findViewById(
            R.id.session_definition_remove_github_sessions_not_in_list_checkbox);
        checkbox.setChecked(false);
        activity.findViewById(R.id.session_definition_config_save_button).performClick();

        TermuxAppSharedPreferences prefs = TermuxAppSharedPreferences.build(activity, true);
        Assert.assertNotNull(prefs);
        Assert.assertFalse(prefs.shouldRemoveGithubSessionsNotInList());
    }
}
