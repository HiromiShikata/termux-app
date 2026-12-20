package com.termux.app.sessiondefinition;

public final class SessionDefinitionUrlProbeResult {

    private final boolean accepted;
    private final String failureDescription;

    private SessionDefinitionUrlProbeResult(boolean accepted, String failureDescription) {
        this.accepted = accepted;
        this.failureDescription = failureDescription;
    }

    public static SessionDefinitionUrlProbeResult accepted() {
        return new SessionDefinitionUrlProbeResult(true, null);
    }

    public static SessionDefinitionUrlProbeResult rejected(String failureDescription) {
        return new SessionDefinitionUrlProbeResult(false, failureDescription);
    }

    public boolean isAccepted() {
        return accepted;
    }

    public String getFailureDescription() {
        return failureDescription;
    }
}
