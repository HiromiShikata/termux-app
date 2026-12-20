package com.termux.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.diagnostics.TermuxActivityHolder;
import com.termux.app.sessiondefinition.SessionDefinitionSaveReloadAction;
import com.termux.app.sessiondefinition.SessionDefinitionSaveReloadPlanner;
import com.termux.app.sessiondefinition.SessionDefinitionUrlProbe;
import com.termux.app.sessiondefinition.SessionDefinitionUrlProbeResult;
import com.termux.app.sessiondefinition.SessionDefinitionUrlValidator;
import com.termux.app.sessiondefinition.HttpSessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionParser;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxPreferenceConstants;
import com.termux.shared.theme.NightMode;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class SessionDefinitionConfigActivity extends AppCompatActivity {

    static SessionDefinitionUrlValidator urlValidator = new SessionDefinitionUrlProbe(
        new HttpSessionDefinitionDocumentFetcher(),
        new SessionDefinitionParser());
    static Executor probeExecutor = Executors.newSingleThreadExecutor();

    public static final String EXTRA_SESSION_DEFINITION_URL =
        "com.termux.app.activities.extra.SESSION_DEFINITION_URL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AppCompatActivityUtils.setNightMode(this, NightMode.getAppNightMode().getName(), true);

        setContentView(R.layout.activity_session_definition_config);
        setTitle(R.string.title_session_definition_config);

        AppCompatActivityUtils.setShowBackButtonInActionBar(this, true);

        EditText urlInput = findViewById(R.id.session_definition_url_input);
        EditText reloadIntervalInput = findViewById(R.id.session_definition_reload_interval_input);
        EditText maxSessionsInput = findViewById(R.id.session_definition_max_sessions_input);
        CheckBox removeGithubSessionsNotInListCheckbox =
            findViewById(R.id.session_definition_remove_github_sessions_not_in_list_checkbox);

        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(this, true);
        if (preferences == null) {
            finish();
            return;
        }

        String initialUrl = getIntent().getStringExtra(EXTRA_SESSION_DEFINITION_URL);
        urlInput.setText(initialUrl == null ? preferences.getSessionDefinitionUrl() : initialUrl);
        reloadIntervalInput.setText(String.valueOf(preferences.getSessionDefinitionReloadIntervalMinutes()));
        maxSessionsInput.setText(String.valueOf(preferences.getSessionDefinitionMaxSessions()));
        removeGithubSessionsNotInListCheckbox.setChecked(preferences.shouldRemoveGithubSessionsNotInList());

        ProgressBar progressBar = findViewById(R.id.session_definition_config_progress);
        TextView status = findViewById(R.id.session_definition_config_status);
        findViewById(R.id.session_definition_config_save_button).setOnClickListener(v -> {
            String url = urlInput.getText().toString().trim();
            String storedUrl = preferences.getSessionDefinitionUrl();
            if (url.isEmpty() || url.equals(storedUrl)) {
                savePreferencesAndReload(preferences, url, reloadIntervalInput, maxSessionsInput,
                    removeGithubSessionsNotInListCheckbox);
                return;
            }

            v.setEnabled(false);
            progressBar.setVisibility(View.VISIBLE);
            status.setVisibility(View.GONE);
            probeExecutor.execute(() -> {
                SessionDefinitionUrlProbeResult result = urlValidator.probe(url);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    if (result.isAccepted()) {
                        savePreferencesAndReload(preferences, url, reloadIntervalInput, maxSessionsInput,
                            removeGithubSessionsNotInListCheckbox);
                    } else {
                        v.setEnabled(true);
                        status.setText(getString(R.string.msg_session_definition_save_rejected,
                            result.getFailureDescription()));
                        status.setVisibility(View.VISIBLE);
                    }
                });
            });
        });
    }

    private void savePreferencesAndReload(TermuxAppSharedPreferences preferences, String url,
                                          EditText reloadIntervalInput, EditText maxSessionsInput,
                                          CheckBox removeGithubSessionsNotInListCheckbox) {
        preferences.setSessionDefinitionUrl(url);
        preferences.setSessionDefinitionReloadIntervalMinutes(
            parseReloadIntervalMinutes(reloadIntervalInput.getText().toString()));
        preferences.setSessionDefinitionMaxSessions(
            parseMaxSessions(maxSessionsInput.getText().toString()));
        preferences.setRemoveGithubSessionsNotInList(removeGithubSessionsNotInListCheckbox.isChecked());
        TermuxActivity termuxActivity = TermuxActivityHolder.get();
        SessionDefinitionSaveReloadAction action =
            SessionDefinitionSaveReloadPlanner.onSaved(termuxActivity != null);
        if (action == SessionDefinitionSaveReloadAction.RELOAD_NOW) {
            termuxActivity.reloadSessionsAndRefreshAllState();
        }
        finish();
    }

    static int parseReloadIntervalMinutes(String value) {
        if (value == null) {
            return 0;
        }
        try {
            int minutes = Integer.parseInt(value.trim());
            return minutes < 0 ? 0 : minutes;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static int parseMaxSessions(String value) {
        if (value == null) {
            return TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS;
        }
        try {
            int maxSessions = Integer.parseInt(value.trim());
            return maxSessions < TermuxPreferenceConstants.TERMUX_APP.MINIMUM_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS
                ? TermuxPreferenceConstants.TERMUX_APP.MINIMUM_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS : maxSessions;
        } catch (NumberFormatException e) {
            return TermuxPreferenceConstants.TERMUX_APP.DEFAULT_VALUE_KEY_SESSION_DEFINITION_MAX_SESSIONS;
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
