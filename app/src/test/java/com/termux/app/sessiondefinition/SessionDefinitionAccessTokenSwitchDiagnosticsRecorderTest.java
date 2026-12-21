package com.termux.app.sessiondefinition;

import com.termux.app.diagnostics.DiagnosticEvent;
import com.termux.app.diagnostics.DiagnosticEventLog;
import com.termux.app.diagnostics.DiagnosticEventType;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionAccessTokenSwitchDiagnosticsRecorderTest {

    @Test
    public void recordsOnlySha256PrefixesForOldAndNewUrls() {
        String oldUrl = "https://console.test/index.v4.json?k=OLD";
        String newUrl = "https://console.test/index.v4.json?k=NEW";
        DiagnosticEventLog log = new DiagnosticEventLog();
        SessionDefinitionAccessTokenSwitchDiagnosticsRecorder recorder =
            new SessionDefinitionAccessTokenSwitchDiagnosticsRecorder(log, () -> 123456789L);

        recorder.record(oldUrl, newUrl);

        DiagnosticEvent event = log.tail(1).get(0);
        String expected = "old_token_sha256_prefix=" + SessionDefinitionUrlTagToken.sha256Prefix(oldUrl)
            + " new_token_sha256_prefix=" + SessionDefinitionUrlTagToken.sha256Prefix(newUrl);
        Assert.assertEquals(123456789L, event.getTimestampMillis());
        Assert.assertEquals(DiagnosticEventType.SESSION_DEFINITION_ACCESS_TOKEN_SWITCHED, event.getType());
        Assert.assertEquals(expected, event.getDetail());
        Assert.assertFalse(event.getDetail().contains("OLD"));
        Assert.assertFalse(event.getDetail().contains("NEW"));
        Assert.assertFalse(event.getDetail().contains("https://"));
    }
}
