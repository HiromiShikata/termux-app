package com.termux.app.ownercall;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class OwnerCallAlertBodyFetcher {

    public static final int MAXIMUM_ATTEMPTS = 6;
    public static final long RETRY_INTERVAL_MILLIS = 10_000L;

    public interface AttemptScheduler {
        void schedule(@NonNull Runnable attempt, long delayMillis);
    }

    public interface Listener {
        void onBodyFetched(@NonNull String body);
        void onAttemptFailed(@NonNull String errorLogMessage, boolean willRetry);
    }

    private final OwnerCallFileTransport transport;
    private final AttemptScheduler scheduler;
    private final Map<String, Integer> generations = new HashMap<>();

    public OwnerCallAlertBodyFetcher(@NonNull OwnerCallFileTransport transport, @NonNull AttemptScheduler scheduler) {
        this.transport = transport;
        this.scheduler = scheduler;
    }

    public void fetch(@NonNull String sessionName, @NonNull String fileUrl, long alertedAtMillis,
                      @NonNull Listener listener) {
        int generation = nextGeneration(sessionName);
        scheduleAttempt(sessionName, fileUrl, alertedAtMillis, listener, generation, 1, 0L);
    }

    private synchronized int nextGeneration(@NonNull String sessionName) {
        Integer currentGeneration = generations.get(sessionName);
        int nextGeneration = currentGeneration == null ? 1 : currentGeneration + 1;
        generations.put(sessionName, nextGeneration);
        return nextGeneration;
    }

    private void scheduleAttempt(@NonNull String sessionName, @NonNull String fileUrl, long alertedAtMillis,
                                 @NonNull Listener listener, int generation, int attempt, long delayMillis) {
        scheduler.schedule(() -> runAttempt(sessionName, fileUrl, alertedAtMillis, listener, generation, attempt),
            delayMillis);
    }

    private void runAttempt(@NonNull String sessionName, @NonNull String fileUrl, long alertedAtMillis,
                            @NonNull Listener listener, int generation, int attempt) {
        if (!isCurrent(sessionName, generation)) return;
        try {
            String body = OwnerCallAlertBody.select(transport.fetch(fileUrl), sessionName, alertedAtMillis);
            if (body != null) {
                if (isCurrent(sessionName, generation)) listener.onBodyFetched(body);
                return;
            }
            fail(sessionName, fileUrl, alertedAtMillis, listener, generation, attempt,
                "no call at or after the alert time was found");
        } catch (IOException exception) {
            fail(sessionName, fileUrl, alertedAtMillis, listener, generation, attempt, exception.getMessage());
        } catch (RuntimeException exception) {
            fail(sessionName, fileUrl, alertedAtMillis, listener, generation, attempt,
                exception.getClass().getName() + ": " + exception.getMessage());
        }
    }

    private void fail(@NonNull String sessionName, @NonNull String fileUrl, long alertedAtMillis,
                      @NonNull Listener listener, int generation, int attempt, String reason) {
        if (!isCurrent(sessionName, generation)) return;
        boolean willRetry = attempt < MAXIMUM_ATTEMPTS;
        String message = "The call alert body of session \"" + sessionName + "\" failed at attempt " + attempt
            + " of " + MAXIMUM_ATTEMPTS + ": " + (reason == null ? "unknown error" : reason)
            + " (owner call file: " + OwnerCallFileUrl.describe(fileUrl) + ")";
        listener.onAttemptFailed(message, willRetry);
        if (willRetry && isCurrent(sessionName, generation)) {
            scheduleAttempt(sessionName, fileUrl, alertedAtMillis, listener, generation, attempt + 1,
                RETRY_INTERVAL_MILLIS);
        }
    }

    private synchronized boolean isCurrent(@NonNull String sessionName, int generation) {
        Integer currentGeneration = generations.get(sessionName);
        return currentGeneration != null && currentGeneration == generation;
    }
}
