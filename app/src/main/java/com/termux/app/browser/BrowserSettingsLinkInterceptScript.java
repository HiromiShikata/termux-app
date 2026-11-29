package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkParser;

import java.util.List;

public final class BrowserSettingsLinkInterceptScript {
    private BrowserSettingsLinkInterceptScript() {}

    public static String source() {
        List<String> settingsLinkPrefixes = SettingsLinkParser.settingsLinkPrefixes();
        StringBuilder prefixes = new StringBuilder("[");
        for (int index = 0; index < settingsLinkPrefixes.size(); index++) {
            if (index > 0) prefixes.append(",");
            prefixes.append("\"")
                .append(javascriptStringLiteral(settingsLinkPrefixes.get(index)))
                .append("\"");
        }
        prefixes.append("]");
        return "window.addEventListener(\"click\", function(event) {"
            + "var anchor = event.target && event.target.closest(\"a[href]\");"
            + "if (!anchor) return;"
            + "var trimmedHref = (anchor.getAttribute(\"href\") || \"\").trim();"
            + "if (!" + prefixes + ".some(function(prefix) { return trimmedHref.startsWith(prefix); })) return;"
            + "event.preventDefault();"
            + "event.stopImmediatePropagation();"
            + "location.assign(trimmedHref);"
            + "}, true);";
    }

    private static String javascriptStringLiteral(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
