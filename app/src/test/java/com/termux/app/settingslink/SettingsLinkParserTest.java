package com.termux.app.settingslink;

import org.junit.Assert;
import org.junit.Test;

import java.util.Collections;
import java.util.Map;

public class SettingsLinkParserTest {

    private static final String BASE_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#";

    private static final class ParseCase {
        final String url;
        final SettingsLinkParseKind kind;
        final SettingsLinkTarget target;
        final Map<String, String> parameters;
        final Integer minVersionCode;

        ParseCase(String url, SettingsLinkParseKind kind, SettingsLinkTarget target,
                  Map<String, String> parameters, Integer minVersionCode) {
            this.url = url;
            this.kind = kind;
            this.target = target;
            this.parameters = parameters;
            this.minVersionCode = minVersionCode;
        }
    }

    @Test
    public void parseRecognizesSettingsLinksAndRejectsInvalidLinks() {
        ParseCase[] cases = new ParseCase[] {
            new ParseCase(BASE_URL + "hs-termux-open=settings", SettingsLinkParseKind.VALID,
                SettingsLinkTarget.SETTINGS, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2Fa%2Bb&min-version-code=120",
                SettingsLinkParseKind.VALID, SettingsLinkTarget.SESSION_DEFINITION_CONFIG,
                Collections.singletonMap("url", "https://example.com/a+b"), 120),
            new ParseCase(BASE_URL + "hs-termux-open=session-definition-config&url=http%3A%2F%2Fexample.com%2Fpath%3Fx%3D1%2B2",
                SettingsLinkParseKind.VALID, SettingsLinkTarget.SESSION_DEFINITION_CONFIG,
                Collections.singletonMap("url", "http://example.com/path?x=1+2"), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&min-version-code=120", SettingsLinkParseKind.VALID,
                SettingsLinkTarget.SETTINGS, Collections.<String, String>emptyMap(), 120),
            new ParseCase("  " + BASE_URL + "hs-termux-open=settings  ", SettingsLinkParseKind.VALID,
                SettingsLinkTarget.SETTINGS, Collections.<String, String>emptyMap(), null),
            new ParseCase("\t" + BASE_URL + "hs-termux-open=settings\t", SettingsLinkParseKind.VALID,
                SettingsLinkTarget.SETTINGS, Collections.<String, String>emptyMap(), null),
            new ParseCase("\r" + BASE_URL + "hs-termux-open=settings\r", SettingsLinkParseKind.VALID,
                SettingsLinkTarget.SETTINGS, Collections.<String, String>emptyMap(), null),
            new ParseCase("\n" + BASE_URL + "hs-termux-open=settings\n", SettingsLinkParseKind.VALID,
                SettingsLinkTarget.SETTINGS, Collections.<String, String>emptyMap(), null),
            new ParseCase("https://github.com/HiromiShikata/termux-app/releases/latest", SettingsLinkParseKind.NOT_SETTINGS_LINK,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "x=1&hs-termux-open=settings", SettingsLinkParseKind.NOT_SETTINGS_LINK,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase("  " + BASE_URL + "hs-termux-open=unknown\t", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=unknown", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&extra=value", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&min-version-code=abc", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&min-version-code=-1", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&min-version-code=1.5", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&min-version-code=", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&min-version-code=99999999999999", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&min-version-code=120&min-version-code=121", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&flag", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&=value", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings&x=", SettingsLinkParseKind.MALFORMED,
                null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=session-definition-config&url=ftp%3A%2F%2Fexample.com",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=session-definition-config&url=javascript%3Aalert(1)",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=session-definition-config&url=file%3A%2F%2Fexample.com",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=session-definition-config&url=example.com%2Fpath",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2Fa%zz",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings literal space",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase(BASE_URL + "hs-termux-open=settings|literal-pipe",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase("http://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase("HTTP://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2F",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase("http://uminoseisaku.com/termux-app/open#hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2F",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase("HTTP://uminoseisaku.com/termux-app/open",
                SettingsLinkParseKind.MALFORMED, null, Collections.<String, String>emptyMap(), null),
            new ParseCase("https://example.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
                SettingsLinkParseKind.NOT_SETTINGS_LINK, null, Collections.<String, String>emptyMap(), null),
            new ParseCase("https://github.com/other/termux-app/releases/latest#hs-termux-open=settings",
                SettingsLinkParseKind.NOT_SETTINGS_LINK, null, Collections.<String, String>emptyMap(), null),
            new ParseCase("https://github.com/HiromiShikata/termux-app/releases/latest#other=settings",
                SettingsLinkParseKind.NOT_SETTINGS_LINK, null, Collections.<String, String>emptyMap(), null),
            new ParseCase(null, SettingsLinkParseKind.NOT_SETTINGS_LINK, null,
                Collections.<String, String>emptyMap(), null)
        };
        for (ParseCase testCase : cases) {
            SettingsLinkParseResult result = SettingsLinkParser.parse(testCase.url);
            Assert.assertEquals(testCase.kind, result.getKind());
            Assert.assertEquals(testCase.target, result.getTarget());
            Assert.assertEquals(testCase.parameters, result.getParameters());
            Assert.assertEquals(testCase.minVersionCode, result.getMinVersionCode());
            if (testCase.kind == SettingsLinkParseKind.MALFORMED) {
                Assert.assertNotNull(result.getMalformedReason());
                if (testCase.url != null && (testCase.url.startsWith("http://")
                    || testCase.url.startsWith("HTTP://"))) {
                    Assert.assertEquals("Settings link must use https", result.getMalformedReason());
                }
            } else {
                Assert.assertNull(result.getMalformedReason());
            }
        }

        String invalidEscapeUrl = BASE_URL
            + "hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2Fa%zz";
        String malformedReason = SettingsLinkParser.parse(invalidEscapeUrl).getMalformedReason();
        Assert.assertFalse(malformedReason.contains(invalidEscapeUrl));
        Assert.assertFalse(malformedReason.contains("https%3A%2F%2Fexample.com%2Fa%zz"));
    }

    @Test
    public void isSettingsLinkUrlRecognizesPrefixedSettingsLinksOnly() {
        String[] cases = new String[] {
            BASE_URL + "hs-termux-open=settings",
            BASE_URL + "hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2Fa%zz",
            BASE_URL + "hs-termux-open=settings literal space",
            BASE_URL + "hs-termux-open=settings|literal-pipe",
            "  " + BASE_URL + "hs-termux-open=settings  ",
            null,
            "https://github.com/example/project",
            "https://github.com/HiromiShikata/termux-app/releases/latest",
            "https://github.com/HiromiShikata/termux-app/releases/latest#assets",
            "http://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
            "HTTP://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
            "http://uminoseisaku.com/termux-app/open#hs-termux-open=settings",
            "HTTP://uminoseisaku.com/termux-app/open",
            "http://github.com/HiromiShikata/termux-app/releases/latest",
            "HTTP://github.com/HiromiShikata/termux-app/releases/latest",
            "https://example.com/x#hs-termux-open=settings"
        };
        boolean[] expected = new boolean[] {true, true, true, true, true, false, false, false, false, true, true, true, true, false, false, false};
        for (int index = 0; index < cases.length; index++) {
            Assert.assertEquals(expected[index], SettingsLinkParser.isSettingsLinkUrl(cases[index]));
        }
    }

    @Test
    public void canonicalUminoseisakuSettingsLinksMatchGitHubParsing() {
        String fragment = "#hs-termux-open=session-definition-config&url=https%3A%2F%2Fexample.com%2Fa%2Bb&min-version-code=120";
        String[] urls = new String[] {
            "https://uminoseisaku.com/termux-app/open" + fragment,
            "https://uminoseisaku.com/termux-app/open/" + fragment
        };
        for (String url : urls) {
            Assert.assertTrue(SettingsLinkParser.isSettingsLinkUrl(url));
            SettingsLinkParseResult result = SettingsLinkParser.parse(url);
            Assert.assertEquals(SettingsLinkParseKind.VALID, result.getKind());
            Assert.assertEquals(SettingsLinkTarget.SESSION_DEFINITION_CONFIG, result.getTarget());
            Assert.assertEquals(Collections.singletonMap("url", "https://example.com/a+b"), result.getParameters());
            Assert.assertEquals(Integer.valueOf(120), result.getMinVersionCode());
        }
    }

    @Test
    public void uminoseisakuLookAlikesAreNotSettingsLinks() {
        String[] urls = new String[] {
            "https://uminoseisaku.com.evil.example/termux-app/open#hs-termux-open=settings",
            "http://uminoseisaku.com/termux-app/open#hs-termux-open=settings",
            "https://uminoseisaku.com/other-path#hs-termux-open=settings",
            "https://uminoseisaku.com/termux-app/openx#hs-termux-open=settings",
            "https://uminoseisaku.com@evil.example/termux-app/open#hs-termux-open=settings",
            "https://github.com.evil.example/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
            "http://github.com.evil.example/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings"
        };
        for (String url : urls) {
            if (url.startsWith("http://uminoseisaku.com")) {
                Assert.assertTrue(SettingsLinkParser.isSettingsLinkUrl(url));
                SettingsLinkParseResult result = SettingsLinkParser.parse(url);
                Assert.assertEquals(SettingsLinkParseKind.MALFORMED, result.getKind());
                Assert.assertEquals("Settings link must use https", result.getMalformedReason());
            } else {
                Assert.assertFalse(SettingsLinkParser.isSettingsLinkUrl(url));
                Assert.assertEquals(SettingsLinkParseKind.NOT_SETTINGS_LINK,
                    SettingsLinkParser.parse(url).getKind());
            }
        }
    }

    @Test
    public void uminoseisakuMissingOrUnknownTargetIsMalformed() {
        String[] urls = new String[] {
            "https://uminoseisaku.com/termux-app/open",
            "https://uminoseisaku.com/termux-app/open#hs-termux-open=unknown-target"
        };
        for (String url : urls) {
            Assert.assertEquals(SettingsLinkParseKind.MALFORMED, SettingsLinkParser.parse(url).getKind());
        }
    }

    @Test
    public void uminoseisakuHostMatchIsCaseInsensitiveAndLookAlikesAreRejected() {
        ParseCase[] cases = new ParseCase[] {
            new ParseCase("https://UMINOSEISAKU.com/termux-app/open#hs-termux-open=settings",
                SettingsLinkParseKind.VALID, SettingsLinkTarget.SETTINGS,
                Collections.<String, String>emptyMap(), null),
            new ParseCase("https://UMINOSEISAKU.com/termux-app/open/#hs-termux-open=settings",
                SettingsLinkParseKind.VALID, SettingsLinkTarget.SETTINGS,
                Collections.<String, String>emptyMap(), null),
            new ParseCase("https://Uminoseisaku.Com/termux-app/open#hs-termux-open=settings",
                SettingsLinkParseKind.VALID, SettingsLinkTarget.SETTINGS,
                Collections.<String, String>emptyMap(), null),
            new ParseCase("https://Uminoseisaku.Com/termux-app/open/#hs-termux-open=settings",
                SettingsLinkParseKind.VALID, SettingsLinkTarget.SETTINGS,
                Collections.<String, String>emptyMap(), null),
            new ParseCase("https://uminoseisaku.com.evil.example/termux-app/open#hs-termux-open=settings",
                SettingsLinkParseKind.NOT_SETTINGS_LINK, null,
                Collections.<String, String>emptyMap(), null),
            new ParseCase("https://uminoseisaku.com@evil.example/termux-app/open#hs-termux-open=settings",
                SettingsLinkParseKind.NOT_SETTINGS_LINK, null,
                Collections.<String, String>emptyMap(), null),
            new ParseCase("http://UMINOSEISAKU.com/termux-app/open#hs-termux-open=settings",
                SettingsLinkParseKind.MALFORMED, null,
                Collections.<String, String>emptyMap(), null)
        };
        for (ParseCase testCase : cases) {
            SettingsLinkParseResult result = SettingsLinkParser.parse(testCase.url);
            Assert.assertEquals(testCase.kind, result.getKind());
            Assert.assertEquals(testCase.target, result.getTarget());
            if (testCase.url.startsWith("http://UMINOSEISAKU.com")) {
                Assert.assertEquals("Settings link must use https", result.getMalformedReason());
            }
        }
    }
}
