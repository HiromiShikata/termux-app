package com.termux.app.terminal;

import com.termux.app.diagnostics.DiagnosticsRequestTagController;
import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionLoader;
import com.termux.app.sessiondefinition.SessionDefinitionParser;
import com.termux.app.sessiondefinition.SessionDefinitionUrlStore;
import com.termux.app.sessiondefinition.SessionDefinitionUrlTagAdoption;
import com.termux.app.sessiondefinition.SessionDefinitionUrlTagController;
import com.termux.app.sessiondefinition.SessionDefinitionUrlTagOutcome;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

@RunWith(RobolectricTestRunner.class)
public class BackgroundOutputTagScannerSessionDefinitionTest {

    private static final String STORED_URL = "https://console.test:9443/in-tmux-by-human/index.v4.json?k=stored&mode=prod";
    private static final String CANDIDATE_URL = "https://console.test:9443/in-tmux-by-human/index.v4.json?k=candidate&mode=prod";
    private static final String GROUP_URL = "https://console.test:9443/in-tmux-by-human/group.v4.json?k=candidate";

    private static final class Store implements SessionDefinitionUrlStore {
        private String url = STORED_URL;

        @Override
        public String getStoredUrl() {
            return url;
        }

        @Override
        public void setStoredUrl(String url) {
            this.url = url;
        }
    }

    private static final class Fetcher implements SessionDefinitionDocumentFetcher {
        private final Map<String, String> documents = new HashMap<>();

        Fetcher() {
            documents.put(CANDIDATE_URL,
                "{\"version\":4,\"projects\":[{\"name\":\"group\",\"path\":\"/in-tmux-by-human/group.v4.json?k=candidate\"}]}");
            documents.put(GROUP_URL, "[{\"story\":\"story\",\"urls\":[\"session\"]}]");
        }

        @Override
        public String fetch(String url) throws IOException {
            String document = documents.get(url);
            if (document == null) throw new IOException(url);
            return document;
        }
    }

    @Test
    public void fourArgumentScannerFeedsSessionDefinitionControllerForAnySession() {
        List<SessionDefinitionUrlTagOutcome> outcomes = new ArrayList<>();
        Executor directExecutor = Runnable::run;
        SessionDefinitionUrlTagController controller = new SessionDefinitionUrlTagController(
            new SessionDefinitionUrlTagAdoption(new Store(), new SessionDefinitionLoader(
                new Fetcher(), new SessionDefinitionParser())), directExecutor, () -> { },
            (outcome, prefix) -> outcomes.add(outcome));
        BackgroundOutputTagScanner scanner = new BackgroundOutputTagScanner(null, null, null, controller);

        scanner.scan("background-session", "<session-definition-url>" + CANDIDATE_URL
            + "</session-definition-url>", false);

        Assert.assertEquals(1, outcomes.size());
        Assert.assertEquals(SessionDefinitionUrlTagOutcome.ADOPTED, outcomes.get(0));
    }

    @Test
    public void threeArgumentScannerStillScansExistingDiagnosticsController() {
        List<String> sessions = new ArrayList<>();
        BackgroundOutputTagScanner scanner = new BackgroundOutputTagScanner(null, null,
            new DiagnosticsRequestTagController(sessions::add));

        scanner.scan("session-a", "<diagnostics-report>report</diagnostics-report>", false);

        Assert.assertEquals(1, sessions.size());
        Assert.assertEquals("session-a", sessions.get(0));
    }
}
