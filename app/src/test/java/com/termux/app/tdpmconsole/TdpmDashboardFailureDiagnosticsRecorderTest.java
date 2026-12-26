package com.termux.app.tdpmconsole;

import com.termux.app.diagnostics.DiagnosticEvent;
import com.termux.app.diagnostics.DiagnosticEventLog;
import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.diagnostics.DiagnosticEventType;

import org.junit.Assert;
import org.junit.Test;

public class TdpmDashboardFailureDiagnosticsRecorderTest {

    @Test
    public void recordsOneDashboardReadFailureEventWithTheFailureReason() {
        DiagnosticEventLog log = DiagnosticEventLogHolder.getInstance();
        int initialEventCount = log.size();
        String reason = "dashboard request timed out";

        new TdpmDashboardFailureDiagnosticsRecorder().recordFailure(reason);

        Assert.assertEquals(initialEventCount + 1, log.size());
        DiagnosticEvent event = log.tail(1).get(0);
        Assert.assertEquals(DiagnosticEventType.TDPM_DASHBOARD_READ_FAILED, event.getType());
        Assert.assertEquals(reason, event.getDetail());
    }
}
