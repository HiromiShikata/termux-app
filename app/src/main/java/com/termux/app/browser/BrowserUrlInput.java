package com.termux.app.browser;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

public final class BrowserUrlInput {

    private static final String SEARCH_URL_PREFIX = "https://www.google.com/search?q=";
    private static final Pattern URI_SCHEME_PREFIX = Pattern.compile("^[A-Za-z][A-Za-z0-9+.-]*://");

    private BrowserUrlInput() {
    }

    @NonNull
    public static String normalize(@Nullable String input) {
        if (input == null) return BrowserTab.DEFAULT_URL;
        String trimmed = input.trim();
        if (trimmed.isEmpty()) return BrowserTab.DEFAULT_URL;
        if (URI_SCHEME_PREFIX.matcher(trimmed).find()) return trimmed;
        if (trimmed.contains(" ") || !trimmed.contains(".")) {
            return SEARCH_URL_PREFIX + Uri.encode(trimmed);
        }
        return "https://" + trimmed;
    }
}
