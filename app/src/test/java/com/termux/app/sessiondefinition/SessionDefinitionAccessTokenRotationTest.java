package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionAccessTokenRotationTest {

    private static final String STORED = "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=OLD";

    @Test
    public void rotatedStoredUrlReplacesOnlyTheKeyValueUnderTheRotationRules() {
        String[][] storedResponseTokenAndExpected = {
            {STORED, "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json", "NEW",
                "https://console.example.test:9443/in-tmux-by-human/alpha.v3.json?k=NEW"},
            {"https://h.example.test/a.json?x=1&k=OLD&y=2#frag", "https://h.example.test/a.json", "NEW",
                "https://h.example.test/a.json?x=1&k=NEW&y=2#frag"},
            {"https://h.example.test/a.json?k=OLD", "https://H.EXAMPLE.TEST/other.json", "NEW",
                "https://h.example.test/a.json?k=NEW"},
            {"https://h.example.test/a.json?k=SAME", "https://h.example.test/a.json", "SAME", null},
            {STORED, "https://other.example.test/a.json", "NEW", null},
            {STORED, "http://console.example.test:9443/a.json", "NEW", null},
            {"http://h.example.test/a.json?k=OLD", "https://h.example.test/a.json", "NEW", null},
            {"https://h.example.test/a.json?x=1", "https://h.example.test/a.json", "NEW", null},
            {"https://h.example.test/a.json", "https://h.example.test/a.json", "NEW", null},
            {STORED, "https://console.example.test:9443/a.json", "NEW VALUE", null},
            {STORED, "https://console.example.test:9443/a.json", "NEW&x=1", null},
            {STORED, "https://console.example.test:9443/a.json", "NEW#frag", null},
            {STORED, "https://console.example.test:9443/a.json", "", null},
            {STORED, "https://console.example.test:9443/a.json", null, null},
            {"", "https://h.example.test/a.json", "NEW", null},
            {null, "https://h.example.test/a.json", "NEW", null},
            {STORED, null, "NEW", null},
            {"not a url?k=OLD", "https://h.example.test/a.json", "NEW", null},
        };
        for (String[] testCase : storedResponseTokenAndExpected) {
            Assert.assertEquals(
                "stored=" + testCase[0] + " response=" + testCase[1] + " token=" + testCase[2],
                testCase[3],
                SessionDefinitionAccessTokenRotation.rotatedStoredUrl(testCase[0], testCase[1], testCase[2]));
        }
    }

    @Test
    public void headerNameIsTheTdpmConsoleContract() {
        Assert.assertEquals("X-Tdpm-Console-Current-Access-Token",
            SessionDefinitionAccessTokenRotation.CURRENT_ACCESS_TOKEN_HEADER);
    }
}
