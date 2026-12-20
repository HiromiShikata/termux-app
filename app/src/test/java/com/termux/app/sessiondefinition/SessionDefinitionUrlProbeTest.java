package com.termux.app.sessiondefinition;

import org.json.JSONException;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionUrlProbeTest {

    private static final String INDEX_URL = "https://example.test/base/index.json";
    private static final String VALID_INDEX_JSON = "{\"projects\":[\"alpha\"]}";

    private interface FetchAction {
        String fetch() throws IOException;
    }

    private static final class FakeFetcher implements SessionDefinitionDocumentFetcher {
        private final FetchAction action;

        FakeFetcher(FetchAction action) {
            this.action = action;
        }

        @Override
        public String fetch(String url) throws IOException {
            return action.fetch();
        }
    }

    @Test
    public void probeAcceptsParseableIndexJson() {
        SessionDefinitionUrlProbeResult result = probe(() -> VALID_INDEX_JSON);

        Assert.assertTrue(result.isAccepted());
        Assert.assertNull(result.getFailureDescription());
    }

    @Test
    public void probeRejectsHttp401WithoutThrowing() {
        SessionDefinitionUrlProbeResult result = probe(() -> {
            throw new SessionDefinitionHttpStatusException(401, "Unauthorized");
        });

        Assert.assertFalse(result.isAccepted());
        Assert.assertEquals("HTTP 401", result.getFailureDescription());
    }

    @Test
    public void probeRejectsOtherHttpErrorWithoutThrowing() {
        SessionDefinitionUrlProbeResult result = probe(() -> {
            throw new SessionDefinitionHttpStatusException(500, "Server error");
        });

        Assert.assertFalse(result.isAccepted());
        Assert.assertEquals("HTTP 500", result.getFailureDescription());
    }

    @Test
    public void probeRejectsNetworkErrorsWithoutThrowing() {
        FetchAction[] actions = new FetchAction[] {
            () -> {
                throw new UnknownHostException("example.test");
            },
            () -> {
                throw new SocketTimeoutException("timed out");
            }
        };

        for (FetchAction action : actions) {
            SessionDefinitionUrlProbeResult result = probe(action);

            Assert.assertFalse(result.isAccepted());
            Assert.assertTrue(result.getFailureDescription().startsWith("Network error:"));
        }
    }

    @Test
    public void probeRejectsParseErrorsWithoutThrowing() {
        SessionDefinitionParser parser = new SessionDefinitionParser();
        Assert.assertThrows(JSONException.class, () -> parser.parseIndex("not json", INDEX_URL));

        SessionDefinitionUrlProbeResult result = probe(() -> "not json");

        Assert.assertFalse(result.isAccepted());
        Assert.assertTrue(result.getFailureDescription().startsWith("Invalid session definition:"));
    }

    @Test
    public void probeRejectsEmptyUrlWithoutCallingFetcher() {
        SessionDefinitionUrlProbeResult result = probe("", () -> {
            Assert.fail("fetcher called");
            return null;
        });

        Assert.assertFalse(result.isAccepted());
        Assert.assertEquals("Empty URL", result.getFailureDescription());
    }

    @Test
    public void probeRejectsWhitespaceOnlyUrlWithoutCallingFetcher() {
        SessionDefinitionUrlProbeResult result = probe("  \t\n  ", () -> {
            Assert.fail("fetcher called");
            return null;
        });

        Assert.assertFalse(result.isAccepted());
        Assert.assertEquals("Empty URL", result.getFailureDescription());
    }

    private SessionDefinitionUrlProbeResult probe(FetchAction action) {
        return probe(INDEX_URL, action);
    }

    private SessionDefinitionUrlProbeResult probe(String url, FetchAction action) {
        SessionDefinitionUrlValidator validator = new SessionDefinitionUrlProbe(
            new FakeFetcher(action),
            new SessionDefinitionParser());
        try {
            return validator.probe(url);
        } catch (RuntimeException exception) {
            Assert.fail("probe threw " + exception.getClass().getSimpleName());
            return null;
        }
    }
}
