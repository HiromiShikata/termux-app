package com.termux.app.sessiondefinition;

import com.termux.app.diagnostics.DiagnosticEventLog;
import com.termux.app.diagnostics.DiagnosticEventType;

import java.util.function.LongSupplier;

public final class SessionDefinitionAccessTokenSwitchDiagnosticsRecorder
    implements SessionDefinitionAccessTokenSwitchRecorder {

    private final DiagnosticEventLog log;
    private final LongSupplier nowMillis;

    public SessionDefinitionAccessTokenSwitchDiagnosticsRecorder(DiagnosticEventLog log, LongSupplier nowMillis) {
        this.log = log;
        this.nowMillis = nowMillis;
    }

    @Override
    public void record(String oldUrl, String newUrl) {
        log.record(nowMillis.getAsLong(), DiagnosticEventType.SESSION_DEFINITION_ACCESS_TOKEN_SWITCHED,
            "old_token_sha256_prefix=" + SessionDefinitionUrlTagToken.sha256Prefix(oldUrl)
                + " new_token_sha256_prefix=" + SessionDefinitionUrlTagToken.sha256Prefix(newUrl));
    }
}
