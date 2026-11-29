package com.termux.app.sessiondefinition;

import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.diagnostics.DiagnosticEventType;

public final class SessionDefinitionSaveReloadPlanner {

    private SessionDefinitionSaveReloadPlanner() {
    }

    public static SessionDefinitionSaveReloadAction onSaved(boolean terminalAlive) {
        if (terminalAlive) {
            return SessionDefinitionSaveReloadAction.RELOAD_NOW;
        }
        PendingSessionDefinitionReload.request();
        DiagnosticEventLogHolder.record(DiagnosticEventType.SESSION_DEFINITION_RELOAD_DEFERRED,
            "saved session definition loads when the terminal resumes");
        return SessionDefinitionSaveReloadAction.DEFER_TO_NEXT_RESUME;
    }
}
