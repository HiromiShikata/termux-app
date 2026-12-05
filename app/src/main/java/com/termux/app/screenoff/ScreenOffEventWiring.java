package com.termux.app.screenoff;

import android.content.Context;

import com.termux.shared.logger.Logger;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ScreenOffEventWiring {

    private static final String LOG_TAG = "ScreenOffEventWiring";

    private ScreenOffEventWiring() {
    }

    public static ScreenOffEventSender createSender(Context context) {
        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(context);
        if (preferences == null) {
            Logger.logError(LOG_TAG, "Screen-off events disabled: app preferences are unavailable");
            return null;
        }
        return new ScreenOffEventSender(new HttpUrlScreenOffHttpClient(),
            preferences::getSessionDefinitionUrl);
    }

    public static ExecutorService createExecutor() {
        return Executors.newSingleThreadExecutor();
    }
}
