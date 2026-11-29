package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkParser;

public final class BrowserSettingsLinkInterceptScript {
    private BrowserSettingsLinkInterceptScript() {}

    public static String source() {
        String prefix = javascriptStringLiteral(SettingsLinkParser.SETTINGS_LINK_PREFIX);
        return "window.addEventListener(\"click\", function(event) {"
            + "var anchor = event.target && event.target.closest(\"a[href]\");"
            + "if (!anchor) return;"
            + "var trimmedHref = (anchor.getAttribute(\"href\") || \"\").trim();"
            + "if (!trimmedHref.startsWith(\"" + prefix + "\")) return;"
            + "event.preventDefault();"
            + "event.stopImmediatePropagation();"
            + "location.assign(trimmedHref);"
            + "}, true);";
    }

    private static String javascriptStringLiteral(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
