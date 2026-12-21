package com.termux.app.sessiondefinition;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.termux.shared.logger.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SessionDefinitionRepository {

    public interface OnEntriesLoadedListener {
        void onEntriesLoaded();
    }

    public interface OnEntriesReadyListener {
        void onEntriesReady(@NonNull SessionDefinitionLoadResult result);
    }

    public interface OnLoadFailedListener {
        void onLoadFailed(@NonNull Exception exception);
    }

    private static final String LOG_TAG = "SessionDefinitionRepository";

    private static final SessionDefinitionLoadResult EMPTY_RESULT =
        new SessionDefinitionLoadResult(Collections.emptyList(), 0, Collections.emptyList());

    private final SessionDefinitionLoader loader;

    private final Object stateLock = new Object();

    private interface InFlightWaiter {
        void onLoaded(@NonNull SessionDefinitionLoadResult fetchedResult);
        void onFailed(@NonNull Exception exception);
    }

    private final List<InFlightWaiter> inFlightWaiters = new ArrayList<>();

    private SessionDefinitionLoadResult result = EMPTY_RESULT;

    private boolean loaded;

    private boolean loading;

    private String inFlightBaseUrl;

    private long loadGeneration;

    public SessionDefinitionRepository() {
        this(new SessionDefinitionLoader(new HttpSessionDefinitionDocumentFetcher(), new SessionDefinitionParser()));
    }

    public SessionDefinitionRepository(@NonNull SessionDefinitionUrlStore urlStore) {
        this(urlStore, (oldUrl, newUrl) -> { });
    }

    public SessionDefinitionRepository(@NonNull SessionDefinitionUrlStore urlStore,
                                       SessionDefinitionAccessTokenSwitchRecorder switchRecorder) {
        this(new SessionDefinitionLoader(
            new HttpSessionDefinitionDocumentFetcher(new SessionDefinitionStoredUrlRotator(urlStore, switchRecorder)),
            new SessionDefinitionParser()));
    }

    public SessionDefinitionRepository(@NonNull SessionDefinitionLoader loader) {
        this.loader = loader;
    }

    @NonNull
    public List<SessionDefinitionEntry> getCachedEntries() {
        synchronized (stateLock) {
            return result.getEntries();
        }
    }

    public boolean isLoaded() {
        synchronized (stateLock) {
            return loaded;
        }
    }

    public boolean isLoading() {
        synchronized (stateLock) {
            return loading;
        }
    }

    public void load(@NonNull String baseUrl, @NonNull OnEntriesLoadedListener listener) {
        if (baseUrl.isEmpty()) {
            return;
        }
        boolean notifyImmediately;
        synchronized (stateLock) {
            notifyImmediately = loaded;
            if (!loaded) {
                inFlightWaiters.add(new InFlightWaiter() {
                    @Override
                    public void onLoaded(@NonNull SessionDefinitionLoadResult fetchedResult) {
                        listener.onEntriesLoaded();
                    }

                    @Override
                    public void onFailed(@NonNull Exception exception) {
                    }
                });
                if (loading && baseUrl.equals(inFlightBaseUrl)) {
                    return;
                }
                startFetch(baseUrl);
            }
        }
        if (notifyImmediately) {
            listener.onEntriesLoaded();
        }
    }

    private void startFetch(@NonNull String baseUrl) {
        loading = true;
        inFlightBaseUrl = baseUrl;
        long generation = ++loadGeneration;
        loadInFlight(baseUrl, generation);
    }

    private void loadInFlight(@NonNull String baseUrl, long generation) {
        Handler mainThreadHandler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                SessionDefinitionLoadResult loadResult = loader.load(baseUrl);
                mainThreadHandler.post(() -> {
                    if (generation == loadGeneration) finishSuccessfulLoad(loadResult);
                });
            } catch (Exception exception) {
                Logger.logStackTraceWithMessage(LOG_TAG, SessionDefinitionLogMessages.entriesLoadFailed(baseUrl), exception);
                mainThreadHandler.post(() -> {
                    if (generation == loadGeneration) finishFailedLoad(exception);
                });
            }
        }).start();
    }

    private void finishSuccessfulLoad(@NonNull SessionDefinitionLoadResult fetchedResult) {
        List<InFlightWaiter> waiters;
        SessionDefinitionLoadResult resultToNotify;
        synchronized (stateLock) {
            if (fetchedResult.hasFailedGroups()) {
                List<SessionDefinitionEntry> mergedEntries = new ArrayList<>();
                for (SessionDefinitionEntry entry : fetchedResult.getEntries()) {
                    if (!fetchedResult.getFailedGroupLabels().contains(entry.getGroupLabel())) {
                        mergedEntries.add(entry);
                    }
                }
                for (SessionDefinitionEntry entry : result.getEntries()) {
                    if (fetchedResult.getFailedGroupLabels().contains(entry.getGroupLabel())) {
                        mergedEntries.add(entry);
                    }
                }
                result = new SessionDefinitionLoadResult(mergedEntries, fetchedResult.getTotalGroupCount(),
                    fetchedResult.getFailedGroupLabels());
            } else {
                result = fetchedResult;
            }
            loaded = true;
            loading = false;
            inFlightBaseUrl = null;
            resultToNotify = result;
            waiters = takeInFlightWaiters();
        }
        notifyInFlightWaiters(waiters, resultToNotify, null);
    }

    private void finishFailedLoad(@NonNull Exception exception) {
        List<InFlightWaiter> waiters;
        synchronized (stateLock) {
            loading = false;
            inFlightBaseUrl = null;
            waiters = takeInFlightWaiters();
        }
        notifyInFlightWaiters(waiters, null, exception);
    }

    private List<InFlightWaiter> takeInFlightWaiters() {
        List<InFlightWaiter> waiters = new ArrayList<>(inFlightWaiters);
        inFlightWaiters.clear();
        return waiters;
    }

    private void notifyInFlightWaiters(List<InFlightWaiter> waiters, SessionDefinitionLoadResult fetchedResult, Exception exception) {
        for (InFlightWaiter waiter : waiters) {
            if (exception == null) {
                waiter.onLoaded(fetchedResult);
            } else {
                waiter.onFailed(exception);
            }
        }
    }

    public void loadForRebuild(@NonNull String baseUrl, @NonNull OnEntriesReadyListener onEntriesReady, @NonNull OnLoadFailedListener onLoadFailed) {
        loadForRebuild(baseUrl, false, onEntriesReady, onLoadFailed);
    }

    public void loadForRebuild(@NonNull String baseUrl, boolean forceRefresh, @NonNull OnEntriesReadyListener onEntriesReady, @NonNull OnLoadFailedListener onLoadFailed) {
        Handler mainThreadHandler = new Handler(Looper.getMainLooper());
        synchronized (stateLock) {
            if (loaded && !forceRefresh) {
                SessionDefinitionLoadResult cachedResult = result;
                mainThreadHandler.post(() -> onEntriesReady.onEntriesReady(cachedResult));
                return;
            }
            InFlightWaiter waiter = new InFlightWaiter() {
                @Override
                public void onLoaded(@NonNull SessionDefinitionLoadResult fetchedResult) {
                    onEntriesReady.onEntriesReady(fetchedResult);
                }

                @Override
                public void onFailed(@NonNull Exception exception) {
                    onLoadFailed.onLoadFailed(exception);
                }
            };
            inFlightWaiters.add(waiter);
            if (loading && baseUrl.equals(inFlightBaseUrl)) {
                return;
            }
            startFetch(baseUrl);
        }
    }
}
