package com.termux.app.sessiondefinition;

import com.termux.app.diagnostics.DiagnosticEvent;
import com.termux.app.diagnostics.DiagnosticEventLog;
import com.termux.app.diagnostics.DiagnosticEventType;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionUrlTagDiagnosticsRecorderTest {

    @Test
    public void recordsOutcomePrefixAndTimestampWithoutSensitiveValues() {
        DiagnosticEventLog log = new DiagnosticEventLog();
        SessionDefinitionUrlTagDiagnosticsRecorder recorder =
            new SessionDefinitionUrlTagDiagnosticsRecorder(log, () -> 123456789L);

        recorder.record(SessionDefinitionUrlTagOutcome.LOAD_FAILED, "348e9df2");

        DiagnosticEvent event = log.tail(1).get(0);
        Assert.assertEquals(123456789L, event.getTimestampMillis());
        Assert.assertEquals(DiagnosticEventType.SESSION_DEFINITION_URL_TAG, event.getType());
        Assert.assertEquals("outcome=LOAD_FAILED token_sha256_prefix=348e9df2", event.getDetail());
        Assert.assertFalse(event.getDetail().contains("new-token"));
        Assert.assertFalse(event.getDetail().contains("https://"));
    }

    @Test
    public void recordsExecutorShutdownOutcomeAndPrefix() {
        DiagnosticEventLog log = new DiagnosticEventLog();
        SessionDefinitionUrlTagDiagnosticsRecorder recorder =
            new SessionDefinitionUrlTagDiagnosticsRecorder(log, () -> 123456789L);

        recorder.record(SessionDefinitionUrlTagOutcome.EXECUTOR_SHUT_DOWN, "348e9df2");

        DiagnosticEvent event = log.tail(1).get(0);
        Assert.assertEquals("outcome=EXECUTOR_SHUT_DOWN token_sha256_prefix=348e9df2", event.getDetail());
    }
}
