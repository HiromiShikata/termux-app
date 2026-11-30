package com.termux.app.consoleurl;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;

public class ConsoleUrlTransportPolicyTest {

    @Test
    public void evaluatesConsoleUrlTransportCases() {
        String token = "policy-test-token";
        String[][] cases = {
            {"https public host", "https://example.invalid/api", "allowed", "", ""},
            {"HTTPS upper-case", "HTTPS://example.invalid/api", "allowed", "", ""},
            {"http IPv4 loopback", "http://127.0.0.1/api", "allowed", "", ""},
            {"http localhost", "http://localhost/api", "allowed", "", ""},
            {"http IPv6 loopback", "http://[::1]:8080/api", "allowed", "", ""},
            {"http non-loopback", "http://example.invalid/api?k=" + token, "refused", "http", "example.invalid"},
            {"http private IP", "http://10.0.0.5/", "refused", "http", "10.0.0.5"},
            {"ftp non-loopback", "ftp://example.invalid/", "refused", "ftp", "example.invalid"},
            {"malformed", "not a URL?k=" + token, "allowed", "", ""},
        };

        for (String[] testCase : cases) {
            try {
                ConsoleUrlTransportPolicy.requireHttpsOrLoopback(testCase[1]);
                Assert.assertEquals(testCase[0], "allowed", testCase[2]);
            } catch (InsecureConsoleUrlException failure) {
                Assert.assertEquals(testCase[0], "refused", testCase[2]);
                Assert.assertTrue(testCase[0], failure.getMessage().contains(testCase[3]));
                Assert.assertTrue(testCase[0], failure.getMessage().contains(testCase[4]));
                Assert.assertFalse(testCase[0], failure.getMessage().contains(token));
                Assert.assertFalse(testCase[0], failure.getMessage().contains("?k="));
            } catch (IOException unexpected) {
                Assert.fail(testCase[0] + " got unexpected IOException: " + unexpected);
            }
        }
    }
}
