package com.termux.app.tdpmconsole;

import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.diagnostics.DiagnosticEventType;

public final class TdpmDashboardFailureDiagnosticsRecorder implements TdpmDashboardDiagnosticsRecorder {

    @Override
    public void recordFailure(String reason) {
        DiagnosticEventLogHolder.getInstance().record(
            System.currentTimeMillis(), DiagnosticEventType.TDPM_DASHBOARD_READ_FAILED, reason);
    }
}
