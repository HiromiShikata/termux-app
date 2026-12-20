package com.termux.app.sessiondefinition;

public enum SessionDefinitionUrlTagOutcome {
    ADOPTED,
    REJECTED_DIFFERENT_ENDPOINT,
    REJECTED_NO_STORED_URL,
    ALREADY_CURRENT,
    LOAD_FAILED,
    STORED_URL_CHANGED_DURING_LOAD,
    EXECUTOR_SHUT_DOWN
}
