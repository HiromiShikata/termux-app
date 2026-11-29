package com.termux.app.settingslink;

import java.util.Collections;
import java.util.Map;

public final class SettingsLinkParseResult {
    private final SettingsLinkParseKind kind;
    private final SettingsLinkTarget target;
    private final Map<String, String> parameters;
    private final Integer minVersionCode;
    private final String malformedReason;

    private SettingsLinkParseResult(SettingsLinkParseKind kind, SettingsLinkTarget target,
                                    Map<String, String> parameters, Integer minVersionCode,
                                    String malformedReason) {
        this.kind = kind;
        this.target = target;
        this.parameters = Collections.unmodifiableMap(parameters);
        this.minVersionCode = minVersionCode;
        this.malformedReason = malformedReason;
    }

    static SettingsLinkParseResult notSettingsLink() {
        return new SettingsLinkParseResult(SettingsLinkParseKind.NOT_SETTINGS_LINK, null,
            Collections.<String, String>emptyMap(), null, null);
    }

    static SettingsLinkParseResult valid(SettingsLinkTarget target, Map<String, String> parameters,
                                         Integer minVersionCode) {
        return new SettingsLinkParseResult(SettingsLinkParseKind.VALID, target, parameters,
            minVersionCode, null);
    }

    static SettingsLinkParseResult malformed(String reason) {
        return new SettingsLinkParseResult(SettingsLinkParseKind.MALFORMED, null,
            Collections.<String, String>emptyMap(), null, reason);
    }

    public SettingsLinkParseKind getKind() { return kind; }
    public SettingsLinkTarget getTarget() { return target; }
    public Map<String, String> getParameters() { return parameters; }
    public Integer getMinVersionCode() { return minVersionCode; }
    public String getMalformedReason() { return malformedReason; }
}
