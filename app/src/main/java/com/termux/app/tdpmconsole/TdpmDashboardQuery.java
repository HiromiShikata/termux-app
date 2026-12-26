package com.termux.app.tdpmconsole;

import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionHttpStatusException;
import com.termux.app.sessiondefinition.SessionDefinitionUrlStore;

import java.io.IOException;

public final class TdpmDashboardQuery {

    private final SessionDefinitionUrlStore urlStore;
    private final SessionDefinitionDocumentFetcher consoleFetcher;
    private final TdpmDashboardDiagnosticsRecorder diagnostics;

    public TdpmDashboardQuery(SessionDefinitionUrlStore urlStore,
                              SessionDefinitionDocumentFetcher consoleFetcher,
                              TdpmDashboardDiagnosticsRecorder diagnostics) {
        this.urlStore = urlStore;
        this.consoleFetcher = consoleFetcher;
        this.diagnostics = diagnostics;
    }

    public String readBody(String callingPackage) {
        if (!TaskerCallerPolicy.isTasker(callingPackage)) {
            diagnostics.recordFailure("caller-denied");
            throw new SecurityException("Caller is not allowed to read the dashboard.");
        }
        String storedUrl = urlStore.getStoredUrl();
        if (storedUrl == null || storedUrl.trim().isEmpty()) {
            return fail("no-stored-url");
        }
        String endpointUrl = TdpmConsoleTxtUrl.fromStoredSessionDefinitionUrl(storedUrl);
        if (endpointUrl == null) {
            return fail("no-access-token");
        }
        try {
            return consoleFetcher.fetch(endpointUrl);
        } catch (SessionDefinitionHttpStatusException exception) {
            return fail("console-http-" + exception.getStatusCode());
        } catch (IOException exception) {
            return fail("console-request-failed");
        }
    }

    private String fail(String reason) {
        diagnostics.recordFailure(reason);
        throw new TdpmDashboardUnavailableException(reason);
    }
}
