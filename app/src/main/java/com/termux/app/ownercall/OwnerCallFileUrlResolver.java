package com.termux.app.ownercall;

import androidx.annotation.NonNull;

import com.termux.app.sessiondefinition.SessionDefinitionEntryMatcher;
import com.termux.app.sessiondefinition.SessionDefinitionRepository;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

public final class OwnerCallFileUrlResolver {

    private final SessionDefinitionRepository repository;

    public OwnerCallFileUrlResolver(@NonNull SessionDefinitionRepository repository) {
        this.repository = repository;
    }

    @NonNull
    public String resolve(@NonNull String sessionName, @NonNull String sessionDefinitionUrl) throws IOException {
        CountDownLatch completion = new CountDownLatch(1);
        AtomicReference<String> fileUrlReference = new AtomicReference<>();
        AtomicReference<Exception> failureReference = new AtomicReference<>();
        repository.loadForRebuild(sessionDefinitionUrl, true, result -> {
            String projectCode = new SessionDefinitionEntryMatcher().findGroupLabelForSessionName(
                result.getEntries(), sessionName);
            fileUrlReference.set(OwnerCallFileUrl.resolve(sessionDefinitionUrl, projectCode, sessionName));
            completion.countDown();
        }, exception -> {
            failureReference.set(exception);
            completion.countDown();
        });
        try {
            completion.await();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("session definitions load was interrupted", exception);
        }
        Exception failure = failureReference.get();
        if (failure != null) {
            throw new IOException("session definitions failed to load: " + failure.getMessage(), failure);
        }
        String fileUrl = fileUrlReference.get();
        if (fileUrl == null) {
            throw new IOException("owner call file URL could not be resolved: no matching project");
        }
        return fileUrl;
    }
}
