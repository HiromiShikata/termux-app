package com.termux.app.sessiondefinition;

import android.content.Context;

import com.termux.shared.logger.Logger;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

public final class TermuxSessionDefinitionUrlStore implements SessionDefinitionUrlStore {

    private static final String LOG_TAG = "TermuxSessionDefinitionUrlStore";

    private final Context context;

    public TermuxSessionDefinitionUrlStore(Context context) {
        this.context = context;
    }

    @Override
    public String getStoredUrl() {
        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(context.getApplicationContext(), true);
        return preferences == null ? "" : preferences.getSessionDefinitionUrl().trim();
    }

    @Override
    public void setStoredUrl(String url) {
        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(context.getApplicationContext(), true);
        if (preferences != null) {
            preferences.setSessionDefinitionUrl(url);
            Logger.logInfo(LOG_TAG, "Replaced the stored session definition access token with the console's current one.");
        }
    }
}
