package com.termux.app.tdpmconsole;

import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.diagnostics.DiagnosticEventType;

public final class TdpmTxtEndpointFailureDiagnosticsRecorder implements TdpmTxtEndpointDiagnosticsRecorder {

    @Override
    public void recordFailure(String reason) {
        DiagnosticEventLogHolder.getInstance().record(System.currentTimeMillis(),
            DiagnosticEventType.TDPM_TXT_ENDPOINT_FAILED, reason);
    }
}
