package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;

@RunWith(RobolectricTestRunner.class)
public class SessionDefinitionUrlTagAdoptionTest {

    private static final class RecordingSwitchRecorder implements SessionDefinitionAccessTokenSwitchRecorder {
        String oldUrl;
        String newUrl;
        int recordCount;

        @Override
        public void record(String oldUrl, String newUrl) {
            this.oldUrl = oldUrl;
            this.newUrl = newUrl;
            recordCount++;
        }
    }

    private static SessionDefinitionUrlTagOutcome adoptWithToken(
        SessionDefinitionUrlTagTestSupport.InMemoryStore store,
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher,
        String candidateUrl,
        String currentAccessToken,
        RecordingSwitchRecorder switchRecorder) {
        SessionDefinitionCurrentAccessTokenCapture tokenCapture =
            new SessionDefinitionCurrentAccessTokenCapture();
        fetcher.tokenCapture = tokenCapture;
        fetcher.tokenToDeliver = currentAccessToken;
        SessionDefinitionLoader loader = SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher);
        return new SessionDefinitionUrlTagAdoption(store, loader, tokenCapture, switchRecorder).adopt(candidateUrl);
    }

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

    @Test
    public void currentCandidateIsAlreadyCurrentWithoutLoadingOrRecording() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
            new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();
        SessionDefinitionCurrentAccessTokenCapture capture = new SessionDefinitionCurrentAccessTokenCapture();
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.ALREADY_CURRENT,
            new SessionDefinitionUrlTagAdoption(store,
                SessionDefinitionUrlTagTestSupport.loaderWithSuccessfulCandidate(fetcher), capture, recorder)
                .adopt(SessionDefinitionUrlTagTestSupport.STORED_URL));
        Assert.assertTrue(fetcher.fetchedUrls.isEmpty());
        Assert.assertEquals(SessionDefinitionUrlTagTestSupport.STORED_URL, store.getStoredUrl());
        Assert.assertEquals(0, recorder.recordCount);
    }

    @Test
    public void loadFailureIgnoresCapturedCurrentToken() {
        String[] failures = {"io", "json", "groups"};
        for (String failure : failures) {
            SessionDefinitionUrlTagTestSupport.InMemoryStore store =
                new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
            SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
                new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
            if ("io".equals(failure)) {
                fetcher.failure = new IOException("network failure");
            } else if ("json".equals(failure)) {
                fetcher.documents.put(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, "not json");
            } else {
                fetcher.documents.put(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL,
                    "{\"version\":4,\"projects\":[{\"name\":\"group\",\"path\":\"/in-tmux-by-human/group.v4.json?k=candidate\"}]}");
                fetcher.failureUrls.add(SessionDefinitionUrlTagTestSupport.GROUP_URL);
            }
            RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();

            Assert.assertEquals(SessionDefinitionUrlTagOutcome.LOAD_FAILED,
                adoptWithToken(store, fetcher, SessionDefinitionUrlTagTestSupport.CANDIDATE_URL,
                    "NEW", recorder));
            Assert.assertEquals(SessionDefinitionUrlTagTestSupport.STORED_URL, store.getStoredUrl());
            Assert.assertEquals(0, recorder.recordCount);
        }
    }

    @Test
    public void missingEmptyAndSameTokenKeepCandidateVerbatimWithoutRecording() {
        String[] currentAccessTokens = {null, "", "candidate"};
        for (String currentAccessToken : currentAccessTokens) {
            SessionDefinitionUrlTagTestSupport.InMemoryStore store =
                new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
            RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();
            Assert.assertEquals(SessionDefinitionUrlTagOutcome.ADOPTED,
                adoptWithToken(store, new SessionDefinitionUrlTagTestSupport.RecordingFetcher(),
                    SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, currentAccessToken, recorder));
            Assert.assertEquals(SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, store.getStoredUrl());
            Assert.assertEquals(0, recorder.recordCount);
        }
    }

    @Test
    public void differentTokenReplacesOnlyCandidateKeyAndRecordsSwitch() {
        String candidate = "https://console.test:9443/in-tmux-by-human/index.v4.json?mode=prod&k=OLD";
        String rotated = "https://console.test:9443/in-tmux-by-human/index.v4.json?mode=prod&k=NEW";
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
            new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        fetcher.documents.put(candidate,
            "{\"version\":4,\"projects\":[]}");
        RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();
        SessionDefinitionCurrentAccessTokenCapture capture = new SessionDefinitionCurrentAccessTokenCapture();
        fetcher.tokenCapture = capture;
        fetcher.tokenToDeliver = "NEW";

        Assert.assertEquals(SessionDefinitionUrlTagOutcome.ADOPTED,
            new SessionDefinitionUrlTagAdoption(store,
                new SessionDefinitionLoader(fetcher, new SessionDefinitionParser()), capture, recorder)
                .adopt(candidate));
        Assert.assertEquals(rotated, store.getStoredUrl());
        Assert.assertEquals(candidate, recorder.oldUrl);
        Assert.assertEquals(rotated, recorder.newUrl);
        Assert.assertEquals(1, recorder.recordCount);
    }

    @Test
    public void currentTokenMakesOldCandidateAlreadyCurrentAndOlderCandidateRotatesToIt() {
        String current = SessionDefinitionUrlTagTestSupport.CANDIDATE_URL.replace("k=candidate", "k=NEW");
        String old = SessionDefinitionUrlTagTestSupport.CANDIDATE_URL;
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
            new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        fetcher.documents.put(old,
            "{\"version\":4,\"projects\":[{\"name\":\"group\",\"path\":\"/in-tmux-by-human/group.v4.json?k=candidate\"}]}");
        fetcher.documents.put(SessionDefinitionUrlTagTestSupport.GROUP_URL, "[{\"story\":\"story\",\"urls\":[\"session\"]}]");

        SessionDefinitionUrlTagTestSupport.InMemoryStore alreadyCurrent =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(current);
        RecordingSwitchRecorder alreadyRecorder = new RecordingSwitchRecorder();
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.ALREADY_CURRENT,
            adoptWithToken(alreadyCurrent, fetcher, old, "NEW", alreadyRecorder));
        Assert.assertEquals(current, alreadyCurrent.getStoredUrl());
        Assert.assertEquals(0, alreadyRecorder.recordCount);

        SessionDefinitionUrlTagTestSupport.InMemoryStore older =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(
                "https://console.test:9443/in-tmux-by-human/index.v4.json?k=OLDER&mode=prod");
        RecordingSwitchRecorder olderRecorder = new RecordingSwitchRecorder();
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.ADOPTED,
            adoptWithToken(older, fetcher, old, "NEW", olderRecorder));
        Assert.assertEquals(current, older.getStoredUrl());
        Assert.assertEquals(1, olderRecorder.recordCount);
    }

    @Test
    public void invalidTokenKeepsCandidateAndNeverChangesEndpoint() {
        String[] invalidTokens = {"new/token", "new token", "new%token"};
        for (String token : invalidTokens) {
            String candidate = "https://console.test:9443/in-tmux-by-human/index.v4.json?k=OLD&mode=prod";
            SessionDefinitionUrlTagTestSupport.InMemoryStore store =
                new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
            SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
                new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
            fetcher.documents.put(candidate, "{\"version\":4,\"projects\":[]}");
            RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();
            Assert.assertEquals(SessionDefinitionUrlTagOutcome.ADOPTED,
                adoptWithToken(store, fetcher, candidate,
                    token, recorder));
            Assert.assertEquals(candidate, store.getStoredUrl());
            Assert.assertEquals(0, recorder.recordCount);
        }
    }

    @Test
    public void compareAndSetFailureDoesNotRecordTokenSwitch() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL) {
                @Override
                public boolean compareAndSetStoredUrl(String expectedUrl, String replacementUrl) {
                    setStoredUrl("https://console.test:9443/in-tmux-by-human/index.v4.json?k=changed");
                    return false;
                }
            };
        RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();

        Assert.assertEquals(SessionDefinitionUrlTagOutcome.STORED_URL_CHANGED_DURING_LOAD,
            adoptWithToken(store, new SessionDefinitionUrlTagTestSupport.RecordingFetcher(),
                SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, "NEW", recorder));
        Assert.assertEquals(0, recorder.recordCount);
    }

    @Test
    public void nonSuccessHttpResponseIgnoresHeader() {
        SessionDefinitionUrlTagTestSupport.InMemoryStore store =
            new SessionDefinitionUrlTagTestSupport.InMemoryStore(SessionDefinitionUrlTagTestSupport.STORED_URL);
        SessionDefinitionUrlTagTestSupport.RecordingFetcher fetcher =
            new SessionDefinitionUrlTagTestSupport.RecordingFetcher();
        fetcher.failure = new IOException("Unexpected HTTP response code 401");
        RecordingSwitchRecorder recorder = new RecordingSwitchRecorder();

        Assert.assertEquals(SessionDefinitionUrlTagOutcome.LOAD_FAILED,
            adoptWithToken(store, fetcher, SessionDefinitionUrlTagTestSupport.CANDIDATE_URL, "NEW", recorder));
        Assert.assertEquals(SessionDefinitionUrlTagTestSupport.STORED_URL, store.getStoredUrl());
        Assert.assertEquals(0, recorder.recordCount);
    }
}
