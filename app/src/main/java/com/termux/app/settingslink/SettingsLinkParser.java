package com.termux.app.settingslink;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SettingsLinkParser {
    private static final List<String> SETTINGS_LINK_PREFIXES = Collections.unmodifiableList(Arrays.asList(
        SettingsLinkReleasePage.URL + "#hs-termux-open=",
        "https://uminoseisaku.com/termux-app/open#hs-termux-open=",
        "https://uminoseisaku.com/termux-app/open/#hs-termux-open="));
    public static final String SETTINGS_LINK_PREFIX = SETTINGS_LINK_PREFIXES.get(0);
    private static final String EXPECTED_HOST = "github.com";
    private static final String EXPECTED_PATH = "/HiromiShikata/termux-app/releases/latest";

    private SettingsLinkParser() {}

    public static List<String> settingsLinkPrefixes() {
        return SETTINGS_LINK_PREFIXES;
    }

    public static boolean isSettingsLinkUrl(String url) {
        return acceptedPrefixExists(url == null ? null : url.trim());
    }

    public static boolean uminoseisakuSettingsLinkPathMatches(String url) {
        if (url == null) return false;
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (Exception exception) {
            return false;
        }
        return "https".equalsIgnoreCase(uri.getScheme())
            && "uminoseisaku.com".equalsIgnoreCase(uri.getHost())
            && ("/termux-app/open".equals(uri.getPath()) || "/termux-app/open/".equals(uri.getPath()));
    }

    public static SettingsLinkParseResult parse(String url) {
        if (url == null) return SettingsLinkParseResult.notSettingsLink();
        String trimmedUrl = url.trim();
        boolean acceptedPrefix = acceptedPrefixExists(trimmedUrl);
        boolean uminoseisakuPath = uminoseisakuSettingsLinkPathMatches(trimmedUrl);
        if (!acceptedPrefix && !uminoseisakuPath) {
            return SettingsLinkParseResult.notSettingsLink();
        }
        if (uminoseisakuPath && !acceptedPrefix) {
            return SettingsLinkParseResult.malformed("Settings link URL must use the canonical prefix");
        }
        URI uri;
        try {
            uri = new URI(trimmedUrl);
        } catch (Exception exception) {
            return SettingsLinkParseResult.malformed("Settings link URL is malformed");
        }
        boolean githubSettingsLink = acceptedPrefix && !uminoseisakuPath;
        if (githubSettingsLink && (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
            || !EXPECTED_HOST.equalsIgnoreCase(uri.getHost()) || !EXPECTED_PATH.equals(uri.getPath()))) {
            return SettingsLinkParseResult.notSettingsLink();
        }
        String rawFragment = uri.getRawFragment();
        if (rawFragment == null) return SettingsLinkParseResult.malformed("Missing link fragment");
        Map<String, String> values = new LinkedHashMap<>();
        for (String item : rawFragment.split("&", -1)) {
            int equalsIndex = item.indexOf('=');
            if (equalsIndex < 1) return SettingsLinkParseResult.malformed("Fragment item must contain a key and value");
            String key;
            String value;
            try {
                key = decode(item.substring(0, equalsIndex));
                value = decode(item.substring(equalsIndex + 1));
            } catch (IllegalArgumentException exception) {
                return SettingsLinkParseResult.malformed("Fragment contains invalid percent encoding");
            }
            if (key.isEmpty() || value.isEmpty()) return SettingsLinkParseResult.malformed("Fragment keys and values must not be empty");
            if (values.containsKey(key)) return SettingsLinkParseResult.malformed("Fragment contains duplicate keys");
            values.put(key, value);
        }
        if (!values.containsKey("hs-termux-open")) {
            return uminoseisakuPath
                ? SettingsLinkParseResult.malformed("Missing hs-termux-open target")
                : SettingsLinkParseResult.notSettingsLink();
        }
        String targetName = values.remove("hs-termux-open");
        SettingsLinkTarget target = SettingsLinkTarget.fromWireName(targetName);
        if (target == null) return SettingsLinkParseResult.malformed("Unknown hs-termux-open target");
        Integer minVersionCode = null;
        if (values.containsKey("min-version-code")) {
            String value = values.remove("min-version-code");
            if (!value.matches("[0-9]+")) return SettingsLinkParseResult.malformed("min-version-code must be an integer");
            try {
                minVersionCode = Integer.valueOf(value);
            } catch (NumberFormatException exception) {
                return SettingsLinkParseResult.malformed("min-version-code is out of range");
            }
        }
        if (target == SettingsLinkTarget.SETTINGS && !values.isEmpty()) {
            return SettingsLinkParseResult.malformed("settings does not accept parameters");
        }
        if (target == SettingsLinkTarget.SESSION_DEFINITION_CONFIG) {
            if (values.size() != 1 || !values.containsKey("url")) {
                return SettingsLinkParseResult.malformed("session-definition-config requires only url");
            }
            try {
                URI sessionUri = new URI(values.get("url"));
                if (sessionUri.getScheme() == null || !("http".equalsIgnoreCase(sessionUri.getScheme())
                    || "https".equalsIgnoreCase(sessionUri.getScheme()))) {
                    return SettingsLinkParseResult.malformed("url must be an http or https URI");
                }
            } catch (Exception exception) {
                return SettingsLinkParseResult.malformed("url must be an http or https URI");
            }
        }
        return SettingsLinkParseResult.valid(target, values, minVersionCode);
    }

    private static boolean acceptedPrefixExists(String url) {
        if (url == null) return false;
        for (String prefix : SETTINGS_LINK_PREFIXES) {
            if (url.startsWith(prefix)) return true;
        }
        if (!uminoseisakuSettingsLinkPathMatches(url)) return false;
        try {
            URI uri = new URI(url);
            String rawFragment = uri.getRawFragment();
            return rawFragment != null && rawFragment.startsWith("hs-termux-open=");
        } catch (Exception exception) {
            return false;
        }
    }

    private static String decode(String value) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        StringBuilder plain = new StringBuilder();
        for (int index = 0; index < value.length();) {
            char character = value.charAt(index);
            if (character != '%') {
                plain.append(character);
                index++;
                continue;
            }
            while (index < value.length() && value.charAt(index) == '%') {
                if (index + 2 >= value.length()) throw new IllegalArgumentException();
                int high = Character.digit(value.charAt(index + 1), 16);
                int low = Character.digit(value.charAt(index + 2), 16);
                if (high < 0 || low < 0) throw new IllegalArgumentException();
                bytes.write((high << 4) | low);
                index += 3;
            }
            try {
                CharBuffer decoded = Charset.forName("UTF-8").newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes.toByteArray()));
                plain.append(decoded);
            } catch (CharacterCodingException exception) {
                throw new IllegalArgumentException(exception);
            }
            bytes.reset();
        }
        return plain.toString();
    }
}
