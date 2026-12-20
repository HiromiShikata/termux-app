package com.termux.app.sessiondefinition;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

public final class SessionDefinitionUrlTagController {
    public interface OutcomeRecorder {
        void record(SessionDefinitionUrlTagOutcome outcome, String tokenSha256Prefix);
    }

    private final SessionDefinitionUrlTagAdoption adoption;
    private final Executor executor;
    private final Runnable reloadRequester;
    private final OutcomeRecorder outcomeRecorder;
    private final Map<String, SessionDefinitionUrlTagScanner> scanners = new HashMap<>();

    public SessionDefinitionUrlTagController(SessionDefinitionUrlTagAdoption adoption, Executor executor,
                                             Runnable reloadRequester, OutcomeRecorder outcomeRecorder) {
        this.adoption = adoption;
        this.executor = executor;
        this.reloadRequester = reloadRequester;
        this.outcomeRecorder = outcomeRecorder;
    }

    public void onSessionTextChanged(String sessionKey, String screenText) {
        if (sessionKey == null || screenText == null) return;
        List<String> urls;
        synchronized (scanners) {
            urls = scanners.computeIfAbsent(sessionKey, ignored -> new SessionDefinitionUrlTagScanner()).newUrls(screenText);
        }
        for (String url : urls) {
            try {
                executor.execute(() -> {
                    SessionDefinitionUrlTagOutcome outcome = adoption.adopt(url);
                    outcomeRecorder.record(outcome, SessionDefinitionUrlTagToken.sha256Prefix(url));
                    if (outcome == SessionDefinitionUrlTagOutcome.ADOPTED) reloadRequester.run();
                });
            } catch (RejectedExecutionException ignored) {
                outcomeRecorder.record(SessionDefinitionUrlTagOutcome.EXECUTOR_SHUT_DOWN,
                    SessionDefinitionUrlTagToken.sha256Prefix(url));
            }
        }
    }

    public void forgetSession(String sessionKey) {
        if (sessionKey == null) return;
        synchronized (scanners) {
            scanners.remove(sessionKey);
        }
    }
}
