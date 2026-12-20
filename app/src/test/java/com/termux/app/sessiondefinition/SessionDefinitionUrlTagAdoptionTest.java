package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionUrlTagAdoptionTest {

    @Test
    public void adoptsSuccessfulCandidateAndFetchesCandidateFirst() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
            new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        SessionDefinitionLoader loader =
            SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);

        SessionDefinitionUrlTagOutcome outcome =
            new SessionDefinitionUrlTagAdoption(store, loader).adopt(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL);

        Assert.assertEquals(SessionDefinitionUrlTagOutcome.ADOPTED, outcome);
        Assert.assertEquals(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, store.getStoredUrl());
        Assert.assertEquals(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, fetcher.fetchedUrls.get(0));
    }

    @Test
    public void rejectsWithoutFetchingAndLeavesStoreUnchanged() {
        String[] candidates = {
            "https://other.test:9443/in-tmux-by-human/index.v4.json?k=x&mode=prod",
            SessionDefinitionUrlTagTestSupport.STORED_URL
        };
        SessionDefinitionUrlTagOutcome[] outcomes = {
            SessionDefinitionUrlTagOutcome.REJECTED_DIFFERENT_ENDPOINT,
            SessionDefinitionUrlTagOutcome.ALREADY_CURRENT
        };
        for (int index = 0; index < candidates.length; index++) {
            SessionDefinitionUrlTagTestSupport.InMemoryStore store =
                new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
            SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
                new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
            SessionDefinitionLoader loader =
                SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);

            Assert.assertEquals(outcomes[index], new SessionDefinitionUrlTagAdoption(store, loader).adopt(candidates[index]));
            Assert.assertEquals(SessionDefinitionUrlTagTestSupport.STORED_URL, store.getStoredUrl());
            Assert.assertTrue(fetcher.fetchedUrls.isEmpty());
        }
    }

    @Test
    public void rejectsMissingStoredUrlAndEveryLoadFailureWithoutChangingStore() {
        String[] failures = {"io", "401", "json", "groups"};
        for (String failure : failures) {
            SessionDefinitionUrlTagTestSupport.InMemoryStore store =
                new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
            SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
                new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
            if ("io".equals(failure)) {
                fetcher.failure = new IOException("network failure");
            } else if ("401".equals(failure)) {
                fetcher.failure = new IOException("Unexpected HTTP response code 401");
            } else if ("json".equals(failure)) {
                fetcher.documents.put(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, "not json");
            } else {
                fetcher.documents.put(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL,
                    "{\"version\":4,\"projects\":[{\"name\":\"group\",\"path\":\"/in-tmux-by-human/group.v4.json?k=candidate\"}]}");
                fetcher.failureUrls.add(SessionDefinitionUrlTagTestSupport.GROUP_URL);
            }
            SessionDefinitionLoader loader = new SessionDefinitionLoader(fetcher, new SessionDefinitionParser());

            Assert.assertEquals(SessionDefinitionUrlTagOutcome.LOAD_FAILED,
                new SessionDefinitionUrlTagAdoption(store, loader).adopt(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL));
            Assert.assertEquals(SessionDefinitionUrlTagTestSupport.STORED_URL, store.getStoredUrl());
        }

        SessionDefinitionUrlTagTestSupport.InMemoryStore emptyStore =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(" ");
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
            new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.REJECTED_NO_STORED_URL,
            new SessionDefinitionUrlTagAdoption(emptyStore, loader).adopt(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL));
        Assert.assertTrue(fetcher.fetchedUrls.isEmpty());
    }

    @Test
    public void reportsStoredUrlChangedDuringLoadAndLeavesReplacementUntouched() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
            new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
        fetcher.onFetch = () -> store.setStoredUrl("https://console.test:9443/in-tmux-by-human/index.v4.json?k=other&mode=prod");

        Assert.assertEquals(SessionDefinitionUrlTagOutcome.STORED_URL_CHANGED_DURING_LOAD,
            new SessionDefinitionUrlTagAdoption(store, loader).adopt(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL));
        Assert.assertEquals("https://console.test:9443/in-tmux-by-human/index.v4.json?k=other&mode=prod", store.getStoredUrl());
    }
}
