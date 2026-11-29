package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkRouteResult;
import com.termux.app.settingslink.SettingsLinkRouter;

public final class BrowserSettingsLinkNavigation {
    private static final long DUPLICATE_WINDOW_MILLIS = 500L;

    public interface Clock {
        long nowMillis();
    }

    private final SettingsLinkRouter router;
    private String rememberedConsumedUrl;
    private long rememberedConsumedAtMillis;

    public BrowserSettingsLinkNavigation(SettingsLinkRouter router) {
        this(router, System::currentTimeMillis);
    }

    public BrowserSettingsLinkNavigation(SettingsLinkRouter router, Clock clock) {
        this.router = router;
        this.clock = clock;
    }

    private final Clock clock;

    public boolean consumeOverrideUrlLoading(String url) {
        if (url == null) {
            rememberedConsumedUrl = null;
            return false;
        }
        SettingsLinkRouteResult result = router.route(url);
        if (result == SettingsLinkRouteResult.HANDLED) {
            rememberedConsumedUrl = url;
            rememberedConsumedAtMillis = clock.nowMillis();
            return true;
        }
        rememberedConsumedUrl = null;
        return false;
    }

    public BrowserVisitedHistoryDecision consumeVisitedHistoryUpdate(String url) {
        if (url == null) {
            rememberedConsumedUrl = null;
            return BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK;
        }
        long elapsedMillis = clock.nowMillis() - rememberedConsumedAtMillis;
        if (url.equals(rememberedConsumedUrl) && elapsedMillis < DUPLICATE_WINDOW_MILLIS) {
            return BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK;
        }
        rememberedConsumedUrl = null;
        if (router.route(url) == SettingsLinkRouteResult.HANDLED) {
            rememberedConsumedUrl = url;
            rememberedConsumedAtMillis = clock.nowMillis();
            return BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK;
        }
        return BrowserVisitedHistoryDecision.NOT_SETTINGS_LINK;
    }
}
