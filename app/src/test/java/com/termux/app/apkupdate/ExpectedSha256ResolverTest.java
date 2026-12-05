package com.termux.app.apkupdate;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

public class ExpectedSha256ResolverTest {

    private static final String DOWNLOAD_URL = "https://github.com/HiromiShikata/termux-app/releases/download/v1/termux-app_universal.apk";
    private static final String ASSET_NAME = "termux-app_universal.apk";
    private static final String EXPECTED_HASH = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    public void resolvesExpectedHashAcrossContractCases() {
        List<Case> cases = Arrays.asList(
            new Case("url unresolved", new Sha256SumsUrlResolver(), contentSource(null), new Sha256SumsParser(),
                "SHA-256 sums list URL could not be resolved"),
            new Case("source throws", new Sha256SumsUrlResolver(), contentSource(new IOException("source failed")),
                new Sha256SumsParser(), "SHA-256 sums list could not be fetched or parsed"),
            new Case("parser throws", new Sha256SumsUrlResolver(), contentSource("content"), throwingParser(),
                "SHA-256 sums list could not be fetched or parsed"),
            new Case("asset missing", new Sha256SumsUrlResolver(), contentSource("content"), new Sha256SumsParser(),
                "SHA-256 sums list does not contain asset " + ASSET_NAME),
            new Case("empty hash", new Sha256SumsUrlResolver(), contentSource("content"), emptyParser(),
                "SHA-256 sums list does not contain asset " + ASSET_NAME),
            new Case("success", new Sha256SumsUrlResolver(), contentSource(EXPECTED_HASH + "  " + ASSET_NAME),
                new Sha256SumsParser(), EXPECTED_HASH));

        for (Case testCase : cases) {
            try {
                String result = testCase.resolver().resolve(
                    testCase.name().equals("url unresolved") ? "not-a-url" : DOWNLOAD_URL, ASSET_NAME);
                Assert.assertEquals(testCase.name(), testCase.expected(), result);
            } catch (IOException exception) {
                Assert.assertEquals(testCase.name(), testCase.expected(), exception.getMessage());
            }
        }
    }

    private ExpectedSha256Resolver.SumsSource contentSource(Object result) {
        return url -> {
            if (result instanceof IOException) {
                throw (IOException) result;
            }
            return (String) result;
        };
    }

    private Sha256SumsParser throwingParser() {
        return new Sha256SumsParser() {
            @Override
            public String findExpectedSha256(String content, String assetName) {
                throw new IllegalStateException("parser failed");
            }
        };
    }

    private Sha256SumsParser emptyParser() {
        return new Sha256SumsParser() {
            @Override
            public String findExpectedSha256(String content, String assetName) {
                return "";
            }
        };
    }

    private final class Case {
        private final String name;
        private final Sha256SumsUrlResolver urlResolver;
        private final ExpectedSha256Resolver.SumsSource source;
        private final Sha256SumsParser parser;
        private final String expected;

        private Case(String name, Sha256SumsUrlResolver urlResolver, ExpectedSha256Resolver.SumsSource source,
                     Sha256SumsParser parser, String expected) {
            this.name = name;
            this.urlResolver = urlResolver;
            this.source = source;
            this.parser = parser;
            this.expected = expected;
        }

        private String name() {
            return name;
        }

        private ExpectedSha256Resolver resolver() {
            return new ExpectedSha256Resolver(urlResolver, source::fetch, parser);
        }

        private String expected() {
            return expected;
        }
    }
}
