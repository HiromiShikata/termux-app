package com.termux.app.browser;

public final class BrowserDocumentStartViewportRegistration {
    public interface Registrar {
        void register(String script);
    }

    public interface FailureReporter {
        void report(RuntimeException exception);
    }

    private BrowserDocumentStartViewportRegistration() {
    }

    public static String registeredScript(String script, boolean documentStartSupported,
            Registrar registrar, FailureReporter failureReporter) {
        if (script == null || !documentStartSupported) return null;
        try {
            registrar.register(script);
            return script;
        } catch (RuntimeException exception) {
            failureReporter.report(exception);
            return null;
        }
    }
}
