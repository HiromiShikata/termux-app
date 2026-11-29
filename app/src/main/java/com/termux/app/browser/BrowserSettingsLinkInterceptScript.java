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
            + "var hrefHash = trimmedHref.indexOf(\"#\");"
            + "var locationHash = location.href.indexOf(\"#\");"
            + "var hrefDocument = hrefHash < 0 ? trimmedHref : trimmedHref.substring(0, hrefHash);"
            + "var locationDocument = locationHash < 0 ? location.href : location.href.substring(0, locationHash);"
            + "if (hrefDocument === locationDocument) {"
            + "window.hsSettingsLinkRouter.postMessage(trimmedHref);"
            + "} else {"
            + "location.assign(trimmedHref);"
            + "}"
            + "}, true);";
    }

    private static String javascriptStringLiteral(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
