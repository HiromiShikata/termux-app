package com.termux.app.ownercall;

import android.os.Looper;

import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionLoader;
import com.termux.app.sessiondefinition.SessionDefinitionParser;
import com.termux.app.sessiondefinition.SessionDefinitionRepository;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(RobolectricTestRunner.class)
public class OwnerCallFileUrlResolverTest {

    private static final String SESSION_NAME =
        "https://github.com/example-owner/example-repo/issues/1";
    private static final String INDEX_URL = "https://example.test/base/index.json";

    @Test
    public void waitsForASlowDefinitionLoadInsteadOfFailingAfterTenSeconds() throws Exception {
        CountDownLatch fetchStarted = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        SessionDefinitionRepository repository = repositoryWith(new SessionDefinitionDocumentFetcher() {
            @Override
            public String fetch(String url) throws IOException {
                if (url.equals(INDEX_URL)) {
                    fetchStarted.countDown();
                    try {
                        release.await();
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IOException(exception);
                    }
                    return "{\"projects\":[\"project\"]}";
                }
                return "[{\"story\":\"story\",\"urls\":[\"" + SESSION_NAME + "\"]}]";
            }
        });
        OwnerCallFileUrlResolver resolver = new OwnerCallFileUrlResolver(repository);
        AtomicReference<String> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();

        Thread thread = startResolution(resolver, SESSION_NAME, result, failure);
        Assert.assertTrue(fetchStarted.await(5, TimeUnit.SECONDS));
        waitAndPumpMainLooperForMoreThanTenSeconds();

        Assert.assertTrue(thread.isAlive());
        Assert.assertNull(failure.get());
        Assert.assertNull(result.get());

        release.countDown();
        waitForResolution(thread);

        Assert.assertNull(failure.get());
        Assert.assertEquals(OwnerCallFileUrl.resolve(INDEX_URL, "project", SESSION_NAME), result.get());
    }

    @Test
    public void reportsDefinitionLoadFailure() throws Exception {
        SessionDefinitionRepository repository = repositoryWith(url -> {
            throw new IOException("index unavailable");
        });
        Resolution resolution = resolve(repository, SESSION_NAME);

        Assert.assertTrue(resolution.failure instanceof IOException);
        Assert.assertTrue(resolution.failure.getMessage().startsWith("session definitions failed to load"));
    }

    @Test
    public void resolvesToNaDirectoryWhenNoProjectMatchesTheSessionName() throws Exception {
        SessionDefinitionRepository repository = repositoryWith(url -> {
            if (url.equals(INDEX_URL)) {
                return "{\"projects\":[\"project\"]}";
            }
            return "[{\"story\":\"story\",\"urls\":[\"https://example.test/other\"]}]";
        });
        Resolution resolution = resolve(repository, SESSION_NAME);

        Assert.assertNull(resolution.failure);
        Assert.assertEquals(OwnerCallFileUrl.resolve(INDEX_URL, null, SESSION_NAME),
            resolution.result);
    }

    @Test
    public void reportsWhenSessionDefinitionUrlIsUnusable() throws Exception {
        SessionDefinitionRepository repository = repositoryWith(url ->
            "{\"projects\":[]}");
        Resolution resolution = resolve(repository, SESSION_NAME, "not a URL");

        Assert.assertTrue(resolution.failure instanceof IOException);
        Assert.assertEquals("owner call file URL could not be resolved: no matching project",
            resolution.failure.getMessage());
    }

    private SessionDefinitionRepository repositoryWith(SessionDefinitionDocumentFetcher fetcher) {
        return new SessionDefinitionRepository(
            new SessionDefinitionLoader(fetcher, new SessionDefinitionParser()));
    }

    private Thread startResolution(OwnerCallFileUrlResolver resolver,
                                   String sessionName,
                                   AtomicReference<String> result,
                                   AtomicReference<Exception> failure) {
        return startResolution(resolver, sessionName, result, failure, INDEX_URL);
    }

    private Thread startResolution(OwnerCallFileUrlResolver resolver,
                                   String sessionName,
                                   AtomicReference<String> result,
                                   AtomicReference<Exception> failure,
                                   String sessionDefinitionUrl) {
        Thread thread = new Thread(() -> {
            try {
                result.set(resolver.resolve(sessionName, sessionDefinitionUrl));
            } catch (Exception exception) {
                failure.set(exception);
            }
        });
        thread.start();
        return thread;
    }

    private Resolution resolve(SessionDefinitionRepository repository, String sessionName)
        throws InterruptedException {
        return resolve(repository, sessionName, INDEX_URL);
    }

    private Resolution resolve(SessionDefinitionRepository repository, String sessionName,
                               String sessionDefinitionUrl) throws InterruptedException {
        OwnerCallFileUrlResolver resolver = new OwnerCallFileUrlResolver(repository);
        AtomicReference<String> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        Thread thread = startResolution(resolver, sessionName, result, failure, sessionDefinitionUrl);
        waitForResolution(thread);
        return new Resolution(result.get(), failure.get());
    }

    private void waitAndPumpMainLooperForMoreThanTenSeconds() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(10_500L);
        while (System.nanoTime() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10L);
        }
    }

    private void waitForResolution(Thread thread) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
        while (thread.isAlive() && System.nanoTime() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            thread.join(10L);
        }
        Assert.assertFalse(thread.isAlive());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static final class Resolution {
        private final String result;
        private final Exception failure;

        private Resolution(String result, Exception failure) {
            this.result = result;
            this.failure = failure;
        }
    }
}
