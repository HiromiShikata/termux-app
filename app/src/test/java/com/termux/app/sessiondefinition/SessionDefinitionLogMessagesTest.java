package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionLogMessagesTest {

    @Test
    public void loadFailureMessagesRedactAccessTokenValues() {
        String[][] inputAndExpected = {
            {"https://example.test/session.json?k=SECRETTOKEN", "https://example.test/session.json?k=<redacted>"},
            {"https://example.test/session.json?k=SECRETTOKEN&y=2", "https://example.test/session.json?k=<redacted>&y=2"},
        };
        for (String[] testCase : inputAndExpected) {
            String loadFailedMessage = SessionDefinitionLogMessages.loadFailed(testCase[0]);
            String entriesLoadFailedMessage = SessionDefinitionLogMessages.entriesLoadFailed(testCase[0]);

            Assert.assertEquals("Failed to load session definition from " + testCase[1], loadFailedMessage);
            Assert.assertEquals("Failed to load session definition entries from " + testCase[1], entriesLoadFailedMessage);
            Assert.assertFalse(loadFailedMessage.contains("SECRETTOKEN"));
            Assert.assertFalse(entriesLoadFailedMessage.contains("SECRETTOKEN"));
            Assert.assertTrue(loadFailedMessage.contains("k=<redacted>"));
            Assert.assertTrue(entriesLoadFailedMessage.contains("k=<redacted>"));
        }
    }
}
