package com.termux.app.browser;

import android.app.Activity;
import android.content.Intent;

import com.termux.app.activities.SessionDefinitionConfigActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.diagnostics.DiagnosticEventType;
import com.termux.app.settingslink.SettingsLinkRouter;
import com.termux.app.settingslink.SettingsLinkTarget;
import com.termux.shared.logger.Logger;

import java.util.Map;

public final class BrowserSettingsLinkHost implements SettingsLinkRouter.Host {

    public interface Toaster {
        void showLongToast(String text);
    }

    private final Activity activity;
    private final Runnable startAppUpdate;
    private final Toaster toaster;

    public BrowserSettingsLinkHost(Activity activity, Runnable startAppUpdate, Toaster toaster) {
        this.activity = activity;
        this.startAppUpdate = startAppUpdate;
        this.toaster = toaster;
    }

    @Override
    public void openTarget(SettingsLinkTarget target, Map<String, String> parameters) {
        if (target == SettingsLinkTarget.SESSION_DEFINITION_CONFIG) {
            Intent intent = new Intent(activity, SessionDefinitionConfigActivity.class);
            intent.putExtra(SessionDefinitionConfigActivity.EXTRA_SESSION_DEFINITION_URL, parameters.get("url"));
            activity.startActivity(intent);
        } else if (target == SettingsLinkTarget.SETTINGS) {
            activity.startActivity(new Intent(activity, SettingsActivity.class));
        }
    }

    @Override
    public void startAppUpdate() {
        startAppUpdate.run();
    }

    @Override
    public void reportMalformedLink(String url, String reason) {
        DiagnosticEventLogHolder.record(DiagnosticEventType.MALFORMED_SETTINGS_LINK, reason);
        Logger.logWarn("BrowserSettingsLinkHost", "Malformed settings link: " + reason);
        toaster.showLongToast(reason);
    }
}
