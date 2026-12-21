package com.termux.app.sessiondefinition;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

final class SessionDefinitionUrlTagTestSupport {

    static final String STORED_URL = "https://console.test:9443/in-tmux-by-human/index.v4.json?k=stored&mode=prod";
    static final String CANDIDATE_URL = "https://console.test:9443/in-tmux-by-human/index.v4.json?k=candidate&mode=prod";
    static final String GROUP_URL = "https://console.test:9443/in-tmux-by-human/group.v4.json?k=candidate";

    static SessionDefinitionLoader loaderWithSuccessfulCandidate(RecordingFetcher fetcher) {
        fetcher.documents.putIfAbsent(CANDIDATE_URL,
            "{\"version\":4,\"projects\":[{\"name\":\"group\",\"path\":\"/in-tmux-by-human/group.v4.json?k=candidate\"}]}");
        fetcher.documents.putIfAbsent(GROUP_URL, "[{\"story\":\"story\",\"urls\":[\"session\"]}]");
        return new SessionDefinitionLoader(fetcher, new SessionDefinitionParser());
    }

    static class InMemoryStore implements SessionDefinitionUrlStore {
        private String url;

        InMemoryStore(String url) {
            this.url = url;
        }

        @Override
        public String getStoredUrl() {
            return url;
        }

        @Override
        public void setStoredUrl(String url) {
            this.url = url;
        }
    }

    static final class RecordingFetcher implements SessionDefinitionDocumentFetcher {
        final Map<String, String> documents = new HashMap<>();
        final List<String> fetchedUrls = new ArrayList<>();
        IOException failure;
        final Set<String> failureUrls = new HashSet<>();
        Runnable onFetch;
        SessionDefinitionCurrentAccessTokenCapture tokenCapture;
        String tokenToDeliver;

        @Override
        public String fetch(String url) throws IOException {
            fetchedUrls.add(url);
            if (onFetch != null) onFetch.run();
            if (failure != null || failureUrls.contains(url)) {
                throw failure == null ? new IOException("fetch failure for " + url) : failure;
            }
            String document = documents.get(url);
            if (document == null) throw new IOException("No document registered for " + url);
            if (tokenCapture != null && tokenToDeliver != null) {
                tokenCapture.onCurrentAccessTokenReceived(url, tokenToDeliver);
            }
            return document;
        }
    }

    private SessionDefinitionUrlTagTestSupport() {
    }
}
