package com.termux.app.browser;

import com.termux.app.settingslink.SettingsLinkParser;

import java.util.List;

public final class BrowserSettingsLinkInterceptScript {
    private BrowserSettingsLinkInterceptScript() {}

    public static String source() {
        List<SettingsLinkParser.SettingsLinkLocation> locations = SettingsLinkParser.settingsLinkLocations();
        StringBuilder locationsScript = new StringBuilder("[");
        for (int index = 0; index < locations.size(); index++) {
            if (index > 0) locationsScript.append(",");
            SettingsLinkParser.SettingsLinkLocation location = locations.get(index);
            locationsScript.append("{host:\"")
                .append(javascriptStringLiteral(location.getHost()))
                .append("\",path:\"")
                .append(javascriptStringLiteral(location.getPath()))
                .append("\",fragmentRequired:")
                .append(location.isFragmentRequired())
                .append("}");
        }
        locationsScript.append("]");
        return "window.addEventListener(\"click\", function(event) {"
            + "var anchor = event.target && event.target.closest(\"a[href]\");"
            + "if (!anchor) return;"
            + "var trimmedHref = (anchor.getAttribute(\"href\") || \"\").trim();"
            + "var url; try { url = new URL(trimmedHref); } catch (exception) { return; }"
            + "var hostname = url.hostname.toLowerCase();"
            + "if (!" + locationsScript + ".some(function(location) { return hostname === location.host"
            + " && url.pathname === location.path"
            + " && (!location.fragmentRequired || url.hash.startsWith(\"#hs-termux-open=\")); })) return;"
            + "event.preventDefault();"
            + "event.stopImmediatePropagation();"
            + "location.assign(trimmedHref);"
            + "}, true);";
    }

    private static String javascriptStringLiteral(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
