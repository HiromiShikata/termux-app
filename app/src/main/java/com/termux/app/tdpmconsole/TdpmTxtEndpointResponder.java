package com.termux.app.tdpmconsole;

import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionHttpStatusException;
import com.termux.app.sessiondefinition.SessionDefinitionUrlStore;

import java.io.IOException;

public final class TdpmTxtEndpointResponder {

    private final SessionDefinitionUrlStore urlStore;
    private final SessionDefinitionDocumentFetcher documentFetcher;
    private final TdpmTxtEndpointDiagnosticsRecorder diagnostics;

    public TdpmTxtEndpointResponder(SessionDefinitionUrlStore urlStore,
                                    SessionDefinitionDocumentFetcher documentFetcher,
                                    TdpmTxtEndpointDiagnosticsRecorder diagnostics) {
        this.urlStore = urlStore;
        this.documentFetcher = documentFetcher;
        this.diagnostics = diagnostics;
    }

    public TdpmTxtHttpResponse respond(String method, String requestTarget) {
        if (!"GET".equals(method)) return response(405, "Method Not Allowed", "Only GET is served.\n");
        if (!isEndpointPath(requestTarget)) return response(404, "Not Found", "Not Found.\n");
        String endpointUrl = TdpmConsoleTxtUrl.fromStoredSessionDefinitionUrl(urlStore.getStoredUrl());
        if (endpointUrl == null) {
            String storedUrl = urlStore.getStoredUrl();
            String reason = storedUrl == null || storedUrl.trim().isEmpty() ? "no-stored-url" : "no-access-token";
            diagnostics.recordFailure(reason);
            return response(503, "Service Unavailable", "no-stored-url".equals(reason)
                ? "No session definition URL is stored.\n"
                : "The stored session definition URL has no access token.\n");
        }
        try {
            return new TdpmTxtHttpResponse(200, "OK", "text/plain; charset=utf-8", documentFetcher.fetch(endpointUrl));
        } catch (SessionDefinitionHttpStatusException exception) {
            diagnostics.recordFailure("console-http-" + exception.getStatusCode());
            return response(502, "Bad Gateway", "Console returned HTTP " + exception.getStatusCode() + ".\n");
        } catch (IOException exception) {
            diagnostics.recordFailure("console-request-failed");
            return response(502, "Bad Gateway", "Console request failed: " + exception.getClass().getSimpleName() + ".\n");
        }
    }

    private static boolean isEndpointPath(String requestTarget) {
        if (requestTarget == null) return false;
        int queryStart = requestTarget.indexOf('?');
        String path = queryStart < 0 ? requestTarget : requestTarget.substring(0, queryStart);
        return "/tdpm.txt".equals(path);
    }

    private static TdpmTxtHttpResponse response(int statusCode, String reasonPhrase, String body) {
        return new TdpmTxtHttpResponse(statusCode, reasonPhrase, "text/plain; charset=utf-8", body);
    }
}
