package com.termux.app.sessiondefinition;

import com.termux.app.diagnostics.DiagnosticEventLog;
import com.termux.app.diagnostics.DiagnosticEventType;

import java.util.function.LongSupplier;

public final class SessionDefinitionUrlTagDiagnosticsRecorder implements SessionDefinitionUrlTagController.OutcomeRecorder {
    private final DiagnosticEventLog log;
    private final LongSupplier nowMillis;

    public SessionDefinitionUrlTagDiagnosticsRecorder(DiagnosticEventLog log, LongSupplier nowMillis) {
        this.log = log;
        this.nowMillis = nowMillis;
    }

    @Override
    public void record(SessionDefinitionUrlTagOutcome outcome, String tokenSha256Prefix) {
        log.record(nowMillis.getAsLong(), DiagnosticEventType.SESSION_DEFINITION_URL_TAG,
            "outcome=" + outcome.name() + " token_sha256_prefix=" + tokenSha256Prefix);
    }
}
