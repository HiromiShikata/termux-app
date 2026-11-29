package com.termux.app.browser;

public final class BrowserDocumentStartViewportRegistration {
    public interface Registrar {
        void register(String combinedScript);
    }

    public interface FailureReporter {
        void report(RuntimeException exception);
    }

    private BrowserDocumentStartViewportRegistration() {
    }

    public static String registeredScript(String viewportScript, boolean documentStartSupported,
            Registrar registrar, FailureReporter failureReporter) {
        if (!documentStartSupported) return null;
        String combinedScript = (viewportScript == null ? "" : viewportScript + "\n")
            + BrowserSettingsLinkInterceptScript.source();
        try {
            registrar.register(combinedScript);
            return viewportScript;
        } catch (RuntimeException exception) {
            failureReporter.report(exception);
            return null;
        }
    }
}
