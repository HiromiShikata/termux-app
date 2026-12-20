package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionUrlTagControllerTest {

    private static final class QueuedExecutor implements Executor {
        private final List<Runnable> tasks = new ArrayList<>();

        @Override
        public void execute(Runnable command) {
            tasks.add(command);
        }

        void runAll() {
            for (Runnable task : new ArrayList<>(tasks)) task.run();
            tasks.clear();
        }
    }

    private static final class RejectingExecutor implements Executor {
        @Override
        public void execute(Runnable command) {
            throw new RejectedExecutionException("session definition URL tag executor is shut down");
        }
    }

    @Test
    public void adoptsOncePerSessionTranscriptAndReloadsOnlyAfterAdoption() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher = new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
        QueuedExecutor executor = new QueuedExecutor();
        List<SessionDefinitionUrlTagOutcome> outcomes = new ArrayList<>();
        List<String> prefixes = new ArrayList<>();
        int[] reloads = {0};
        SessionDefinitionUrlTagController controller = new SessionDefinitionUrlTagController(
            new SessionDefinitionUrlTagAdoption(store, loader), executor, () -> reloads[0]++,
            (outcome, prefix) -> { outcomes.add(outcome); prefixes.add(prefix); });
        String transcript = "<session-definition-url>" + SessionDefinitionUrlTagTestSupport.CANDIDATE_URL
            + "</session-definition-url>";

        controller.onSessionTextChanged("session-a", transcript);
        controller.onSessionTextChanged("session-a", transcript);
        Assert.assertEquals(1, executor.tasks.size());
        executor.runAll();
        Assert.assertEquals(1, outcomes.size());
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.ADOPTED, outcomes.get(0));
        Assert.assertEquals("dda18a0e", prefixes.get(0));
        Assert.assertEquals(1, reloads[0]);
    }

    @Test
    public void keepsSessionsIndependentAndRunsSuppliedExecutor() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher = new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
        QueuedExecutor executor = new QueuedExecutor();
        List<SessionDefinitionUrlTagOutcome> outcomes = new ArrayList<>();
        SessionDefinitionUrlTagController controller = new SessionDefinitionUrlTagController(
            new SessionDefinitionUrlTagAdoption(store, loader), executor, () -> { },
            (outcome, prefix) -> outcomes.add(outcome));
        String transcript = "<session-definition-url>" + SessionDefinitionUrlTagTestSupport.CANDIDATE_URL
            + "</session-definition-url>";

        controller.onSessionTextChanged("session-a", transcript);
        controller.onSessionTextChanged("session-b", transcript);
        Assert.assertEquals(2, executor.tasks.size());
        executor.runAll();
        Assert.assertEquals(2, outcomes.size());
    }

    @Test
    public void ignoresNullsAndNeverReloadsRejectedOutcome() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher = new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
        QueuedExecutor executor = new QueuedExecutor();
        List<SessionDefinitionUrlTagOutcome> outcomes = new ArrayList<>();
        int[] reloads = {0};
        SessionDefinitionUrlTagController controller = new SessionDefinitionUrlTagController(
            new SessionDefinitionUrlTagAdoption(store, loader), executor, () -> reloads[0]++,
            (outcome, prefix) -> outcomes.add(outcome));

        controller.onSessionTextChanged(null, "ignored");
        controller.onSessionTextChanged("session-a", null);
        controller.onSessionTextChanged("session-a", "<session-definition-url>https://other.test:9443/in-tmux-by-human/index.v4.json?k=x&mode=prod</session-definition-url>");
        executor.runAll();

        Assert.assertEquals(1, outcomes.size());
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.REJECTED_DIFFERENT_ENDPOINT, outcomes.get(0));
        Assert.assertEquals(0, reloads[0]);
    }

    @Test
    public void ignoresRejectedExecutionAndDoesNotAdoptOrReload() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher = new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
        List<SessionDefinitionUrlTagOutcome> outcomes = new ArrayList<>();
        List<String> prefixes = new ArrayList<>();
        int[] reloads = {0};
        SessionDefinitionUrlTagController controller = new SessionDefinitionUrlTagController(
            new SessionDefinitionUrlTagAdoption(store, loader), new RejectingExecutor(), () -> reloads[0]++,
            (outcome, prefix) -> { outcomes.add(outcome); prefixes.add(prefix); });
        String transcript = "<session-definition-url>" + SessionDefinitionUrlTagTestSupport.CANDIDATE_URL
            + "</session-definition-url>";
        String otherTranscript = "<session-definition-url>"
            + SessionDefinitionUrlTagTestSupport.CANDIDATE_URL.replace("candidate", "candidate-2")
            + "</session-definition-url>";

        controller.onSessionTextChanged("session-a", transcript);
        controller.onSessionTextChanged("session-a", otherTranscript);

        Assert.assertEquals(SessionDefinitionUrlTagTestSupport.STORED_URL, store.getStoredUrl());
        Assert.assertEquals(0, fetcher.fetchedUrls.size());
        Assert.assertEquals(0, reloads[0]);
        Assert.assertEquals(2, outcomes.size());
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.EXECUTOR_SHUT_DOWN, outcomes.get(0));
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.EXECUTOR_SHUT_DOWN, outcomes.get(1));
        Assert.assertEquals(SessionDefinitionUrlTagToken.sha256Prefix(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL), prefixes.get(0));
        Assert.assertEquals(SessionDefinitionUrlTagToken.sha256Prefix(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL.replace("candidate", "candidate-2")), prefixes.get(1));
    }

    @Test
    public void ignoresExecutionAfterExecutorServiceShutdown() {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            executor.shutdownNow();
            SessionDefinitionUrlTagTestSupport.InMemoryStore store =
                new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
            SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher = new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
            SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
            List<SessionDefinitionUrlTagOutcome> outcomes = new ArrayList<>();
            List<String> prefixes = new ArrayList<>();
            int[] reloads = {0};
            SessionDefinitionUrlTagController controller = new SessionDefinitionUrlTagController(
                new SessionDefinitionUrlTagAdoption(store, loader), executor, () -> reloads[0]++,
                (outcome, prefix) -> { outcomes.add(outcome); prefixes.add(prefix); });
            String transcript = "<session-definition-url>" + SessionDefinitionUrlTagTestSupport.CANDIDATE_URL
                + "</session-definition-url>";
            String otherTranscript = "<session-definition-url>"
                + SessionDefinitionUrlTagTestSupport.CANDIDATE_URL.replace("candidate", "candidate-2")
                + "</session-definition-url>";

            controller.onSessionTextChanged("session-a", transcript);
            controller.onSessionTextChanged("session-a", otherTranscript);

            Assert.assertEquals(SessionDefinitionUrlTagTestSupport.STORED_URL, store.getStoredUrl());
            Assert.assertEquals(0, fetcher.fetchedUrls.size());
            Assert.assertEquals(0, reloads[0]);
            Assert.assertEquals(2, outcomes.size());
            Assert.assertEquals(SessionDefinitionUrlTagOutcome.EXECUTOR_SHUT_DOWN, outcomes.get(0));
            Assert.assertEquals(SessionDefinitionUrlTagOutcome.EXECUTOR_SHUT_DOWN, outcomes.get(1));
            Assert.assertEquals(SessionDefinitionUrlTagToken.sha256Prefix(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL), prefixes.get(0));
            Assert.assertEquals(SessionDefinitionUrlTagToken.sha256Prefix(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL.replace("candidate", "candidate-2")), prefixes.get(1));
        } finally {
            executor.shutdownNow();
        }
    }
}
