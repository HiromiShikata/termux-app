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

    public interface FileUrlResolver {
        @NonNull String resolve() throws IOException;
    }

    private final OwnerCallFileTransport transport;
    private final AttemptScheduler scheduler;
    private final Map<String, Integer> generations = new HashMap<>();
    private final Map<String, Long> lastDeliveredCalledAtMillis = new HashMap<>();

    public OwnerCallAlertBodyFetcher(@NonNull OwnerCallFileTransport transport, @NonNull AttemptScheduler scheduler) {
        this.transport = transport;
        this.scheduler = scheduler;
    }

    public void fetch(@NonNull String sessionName, @NonNull String fileUrl, long alertedAtMillis,
                      @NonNull Listener listener) {
        fetch(sessionName, () -> fileUrl, alertedAtMillis, listener);
    }

    public void fetch(@NonNull String sessionName, @NonNull FileUrlResolver fileUrlResolver,
                      long alertedAtMillis, @NonNull Listener listener) {
        int generation = nextGeneration(sessionName);
        scheduleAttempt(sessionName, fileUrlResolver, alertedAtMillis, listener, generation, 1, 0L);
    }

    private synchronized int nextGeneration(@NonNull String sessionName) {
        Integer currentGeneration = generations.get(sessionName);
        int nextGeneration = currentGeneration == null ? 1 : currentGeneration + 1;
        generations.put(sessionName, nextGeneration);
        return nextGeneration;
    }

    private void scheduleAttempt(@NonNull String sessionName, @NonNull FileUrlResolver fileUrlResolver,
                                 long alertedAtMillis,
                                 @NonNull Listener listener, int generation, int attempt, long delayMillis) {
        scheduler.schedule(() -> runAttempt(sessionName, fileUrlResolver, alertedAtMillis, listener, generation, attempt),
            delayMillis);
    }

    private void runAttempt(@NonNull String sessionName, @NonNull FileUrlResolver fileUrlResolver,
                            long alertedAtMillis,
                            @NonNull Listener listener, int generation, int attempt) {
        if (!isCurrent(sessionName, generation)) return;
        String fileUrl = null;
        try {
            fileUrl = fileUrlResolver.resolve();
            String document = transport.fetch(fileUrl);
            Long excludedCalledAtMillis;
            synchronized (this) {
                excludedCalledAtMillis = lastDeliveredCalledAtMillis.get(sessionName);
            }
            String body = OwnerCallAlertBody.select(document, sessionName, alertedAtMillis, excludedCalledAtMillis);
            if (body != null) {
                if (isCurrent(sessionName, generation)) {
                    Long calledAtMillis = OwnerCallAlertBody.selectCalledAtMillis(document, sessionName,
                        alertedAtMillis, excludedCalledAtMillis);
                    synchronized (this) {
                        lastDeliveredCalledAtMillis.put(sessionName, calledAtMillis);
                    }
                    listener.onBodyFetched(body);
                }
                return;
            }
            fail(sessionName, fileUrlResolver, fileUrl, alertedAtMillis, listener, generation, attempt,
                "no call at or after the alert time was found");
        } catch (IOException exception) {
            fail(sessionName, fileUrlResolver, fileUrl, alertedAtMillis, listener, generation, attempt,
                exception.getMessage());
        } catch (RuntimeException exception) {
            fail(sessionName, fileUrlResolver, fileUrl, alertedAtMillis, listener, generation, attempt,
                exception.getClass().getName() + ": " + exception.getMessage());
        }
    }

    private void fail(@NonNull String sessionName, @NonNull FileUrlResolver fileUrlResolver, String fileUrl,
                      long alertedAtMillis,
                      @NonNull Listener listener, int generation, int attempt, String reason) {
        if (!isCurrent(sessionName, generation)) return;
        boolean willRetry = attempt < MAXIMUM_ATTEMPTS;
        String message = "The call alert body of session \"" + sessionName + "\" failed at attempt " + attempt
            + " of " + MAXIMUM_ATTEMPTS + ": " + (reason == null ? "unknown error" : reason)
            + (fileUrl == null ? "" : " (owner call file: " + OwnerCallFileUrl.describe(fileUrl) + ")");
        listener.onAttemptFailed(message, willRetry);
        if (willRetry && isCurrent(sessionName, generation)) {
            scheduleAttempt(sessionName, fileUrlResolver, alertedAtMillis, listener, generation, attempt + 1,
                RETRY_INTERVAL_MILLIS);
        }
    }

    private synchronized boolean isCurrent(@NonNull String sessionName, int generation) {
        Integer currentGeneration = generations.get(sessionName);
        return currentGeneration != null && currentGeneration == generation;
    }
}
