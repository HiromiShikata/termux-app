package com.termux.app.sessiondefinition;

import com.termux.app.diagnostics.DiagnosticEvent;
import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.diagnostics.DiagnosticEventType;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

public class SessionDefinitionSaveReloadPlannerTest {

    @Before
    public void clearPendingReload() {
        PendingSessionDefinitionReload.consume();
    }

    @Test
    public void onSavedTerminalAliveReloadsImmediatelyWithoutPendingRequestOrDiagnostic() {
        int eventCountBefore = DiagnosticEventLogHolder.getInstance().size();

        SessionDefinitionSaveReloadAction action =
            SessionDefinitionSaveReloadPlanner.onSaved(true);

        Assert.assertEquals(SessionDefinitionSaveReloadAction.RELOAD_NOW, action);
        Assert.assertFalse(PendingSessionDefinitionReload.consume());
        Assert.assertEquals(eventCountBefore, DiagnosticEventLogHolder.getInstance().size());
    }

    @Test
    public void onSavedWithoutTerminalDefersUntilNextResumeAndRecordsDiagnostic() {
        SessionDefinitionSaveReloadAction action =
            SessionDefinitionSaveReloadPlanner.onSaved(false);

        Assert.assertEquals(SessionDefinitionSaveReloadAction.DEFER_TO_NEXT_RESUME, action);
        Assert.assertTrue(PendingSessionDefinitionReload.consume());
        DiagnosticEvent event = DiagnosticEventLogHolder.getInstance().tail(1).get(0);
        Assert.assertEquals(DiagnosticEventType.SESSION_DEFINITION_RELOAD_DEFERRED, event.getType());
        Assert.assertEquals("saved session definition loads when the terminal resumes",
            event.getDetail());
    }

    @Test
    public void pendingReloadRequestAndConsumeFollowContract() {
        boolean[][] cases = new boolean[][] {
            {false, false, false},
            {true, true, false},
            {true, true, false}
        };

        for (boolean[] testCase : cases) {
            if (testCase[0]) {
                PendingSessionDefinitionReload.request();
            }
            Assert.assertEquals(testCase[1], PendingSessionDefinitionReload.consume());
            Assert.assertEquals(testCase[2], PendingSessionDefinitionReload.consume());
        }
    }

    @Test
    public void deferredReloadRunsExactlyOnceWhenPending() {
        SessionDefinitionSaveReloadPlanner.onSaved(false);
        final AtomicInteger loadCalls = new AtomicInteger();
        Runnable load = new Runnable() {
            @Override
            public void run() {
                loadCalls.incrementAndGet();
            }
        };

        PendingSessionDefinitionReload.runIfPending(load);
        PendingSessionDefinitionReload.runIfPending(load);
        Assert.assertEquals(1, loadCalls.get());

        PendingSessionDefinitionReload.runIfPending(load);
        Assert.assertEquals(1, loadCalls.get());
    }
}
