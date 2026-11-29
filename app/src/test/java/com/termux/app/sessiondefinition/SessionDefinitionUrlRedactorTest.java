package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionUrlRedactorTest {

    @Test
    public void redactAccessTokenReplacesOnlyAccessTokenValues() {
        String[][] inputAndExpected = {
            {"https://example.test/session.json?k=SECRETTOKEN", "https://example.test/session.json?k=<redacted>"},
            {"https://example.test/session.json?k=SECRETTOKEN&y=2", "https://example.test/session.json?k=<redacted>&y=2"},
            {"https://example.test/session.json?y=2", "https://example.test/session.json?y=2"},
            {"https://example.test/session.json?ak=VALUE", "https://example.test/session.json?ak=VALUE"},
            {"/session.json", "/session.json"},
        };
        for (String[] testCase : inputAndExpected) {
            Assert.assertEquals("input " + testCase[0], testCase[1],
                SessionDefinitionUrlRedactor.redactAccessToken(testCase[0]));
        }
    }
}
