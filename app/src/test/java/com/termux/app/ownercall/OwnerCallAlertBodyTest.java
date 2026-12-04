package com.termux.app.ownercall;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class OwnerCallAlertBodyTest {

    private static final String SESSION_NAME =
        "https://github.com/example-owner/example-repo/issues/1";
    private static final String FILE_SESSION_NAME =
        "https_//github_com/example-owner/example-repo/issues/1";
    private static final long ALERTED_AT_MILLIS = 1_752_394_800_000L;

    private static final class Case {
        final String name;
        final String document;
        final String expected;

        Case(String name, String document, String expected) {
            this.name = name;
            this.document = document;
            this.expected = expected;
        }
    }

    @Test
    public void selectsTheLatestMatchingCallWithinTheTolerance() {
        String older = "older <copy>text</copy>";
        String newer = "🔴\n\nnewer\n> quoted";
        String document = documents(
            call(FILE_SESSION_NAME, "2025-07-13T08:00:00Z", older),
            call(FILE_SESSION_NAME, "2025-07-13T08:20:00Z", newer),
            call("https_//github_com/other-owner/other-repo/issues/2",
                "2025-07-13T08:21:00Z", "other"));

        Assert.assertEquals(OwnerCallBodyDisplayText.of(newer).getText(),
            OwnerCallAlertBody.select(document, SESSION_NAME, ALERTED_AT_MILLIS));
    }

    @Test
    public void ignoresCallsOlderThanTheAlertTolerance() {
        String oldBody = "old body";
        String document = call(FILE_SESSION_NAME, "2025-07-13T08:00:00Z", oldBody);

        Assert.assertNull(OwnerCallAlertBody.select(document, SESSION_NAME, ALERTED_AT_MILLIS));
    }

    @Test
    public void acceptsACallWithinTheToleranceBeforeTheAlert() {
        String body = "within tolerance";
        String document = call(FILE_SESSION_NAME, "2025-07-13T08:18:30Z", body);

        Assert.assertEquals(body,
            OwnerCallAlertBody.select(document, SESSION_NAME, ALERTED_AT_MILLIS));
    }

    @Test
    public void ignoresOtherSessions() {
        String document = call("https_//github_com/other-owner/other-repo/issues/2",
            "2025-07-13T08:20:00Z", "other");

        Assert.assertNull(OwnerCallAlertBody.select(document, SESSION_NAME, ALERTED_AT_MILLIS));
    }

    @Test
    public void returnsNullForMissingEmptyOrBlankDocumentsAndUnparsableCalls() {
        List<Case> cases = Arrays.asList(
            new Case("null", null, null),
            new Case("empty", "", null),
            new Case("blank body", call(FILE_SESSION_NAME, "2025-07-13T08:20:00Z", "   "), null),
            new Case("unparsable calledAt", call(FILE_SESSION_NAME, "not-a-time", "body"), null));

        for (Case testCase : cases) {
            Assert.assertEquals(testCase.name, testCase.expected,
                OwnerCallAlertBody.select(testCase.document, SESSION_NAME, ALERTED_AT_MILLIS));
        }
    }

    @Test
    public void returnsTheDisplayTransformOfTheSelectedRawBody() {
        String rawBody = "🔴\n\nPlease check <copy>the id</copy>\n> quoted line";
        String document = call(FILE_SESSION_NAME, "2025-07-13T08:20:00Z", rawBody);

        Assert.assertEquals(OwnerCallBodyDisplayText.of(rawBody).getText(),
            OwnerCallAlertBody.select(document, SESSION_NAME, ALERTED_AT_MILLIS));
    }

    private static String documents(String... calls) {
        return String.join("", calls);
    }

    private static String call(String sessionName, String calledAt, String body) {
        StringBuilder document = new StringBuilder("---\n");
        document.append("sessionName: \"").append(sessionName).append("\"\n");
        document.append("calledAt: \"").append(calledAt).append("\"\n");
        document.append("body: |2\n");
        for (String line : body.split("\\n", -1)) {
            document.append("  ").append(line).append("\n");
        }
        return document.toString();
    }
}
