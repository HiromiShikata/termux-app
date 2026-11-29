package com.termux.app.settingslink;

import java.util.Map;

public final class SettingsLinkRouter {
    public interface Host {
        void openTarget(SettingsLinkTarget target, Map<String, String> parameters);
        void startAppUpdate();
        void reportMalformedLink(String url, String reason);
    }

    private final Host host;
    private final int installedVersionCode;

    public SettingsLinkRouter(Host host, int installedVersionCode) {
        this.host = host;
        this.installedVersionCode = installedVersionCode;
    }

    public SettingsLinkRouteResult route(String url) {
        String trimmedUrl = url == null ? null : url.trim();
        SettingsLinkParseResult result = SettingsLinkParser.parse(trimmedUrl);
        if (result.getKind() == SettingsLinkParseKind.NOT_SETTINGS_LINK) {
            return SettingsLinkRouteResult.NOT_A_SETTINGS_LINK;
        }
        if (result.getKind() == SettingsLinkParseKind.MALFORMED) {
            host.reportMalformedLink(trimmedUrl, result.getMalformedReason());
            return SettingsLinkRouteResult.HANDLED;
        }
        if (SettingsLinkUpdateGate.decide(result.getMinVersionCode(), installedVersionCode)
            == SettingsLinkAction.START_APP_UPDATE) {
            host.startAppUpdate();
        } else {
            host.openTarget(result.getTarget(), result.getParameters());
        }
        return SettingsLinkRouteResult.HANDLED;
    }
}
