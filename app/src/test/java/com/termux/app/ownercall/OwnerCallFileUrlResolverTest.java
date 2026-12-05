package com.termux.app.ownercall;

import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionLoader;
import com.termux.app.sessiondefinition.SessionDefinitionParser;
import com.termux.app.sessiondefinition.SessionDefinitionRepository;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;

public class OwnerCallFileUrlResolverTest {

    private static final String SESSION_NAME =
        "https://github.com/example-owner/example-repo/issues/1";
    private static final String INDEX_URL = "https://example.test/base/index.json";

    @Test
    public void waitsForASlowDefinitionLoadInsteadOfFailingAfterTenSeconds() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        SessionDefinitionRepository repository = new SessionDefinitionRepository(
            new SessionDefinitionLoader(new SessionDefinitionDocumentFetcher() {
                @Override
                public String fetch(String url) throws IOException {
                    if (url.equals(INDEX_URL)) {
                        try {
                            release.await();
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            throw new IOException(exception);
                        }
                        return "{\"projects\":[\"project\"]}";
                    }
                    return "[{\"story\":\"example-owner/example-repo/issues/1\",\"urls\":[\"https://github.com/example-owner/example-repo/issues/1\"]}]";
                }
            }, new SessionDefinitionParser()));
        OwnerCallFileUrlResolver resolver = new OwnerCallFileUrlResolver(repository);
        java.util.concurrent.atomic.AtomicReference<String> result = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<Exception> failure = new java.util.concurrent.atomic.AtomicReference<>();

        Thread thread = new Thread(() -> {
            try {
                result.set(resolver.resolve(SESSION_NAME, INDEX_URL));
            } catch (Exception exception) {
                failure.set(exception);
            }
        });
        thread.start();
        Thread.sleep(10_500L);
        release.countDown();
        thread.join(5_000L);

        Assert.assertNull(failure.get());
        Assert.assertNotNull(result.get());
        Assert.assertTrue(result.get().contains("project"));
    }
}
