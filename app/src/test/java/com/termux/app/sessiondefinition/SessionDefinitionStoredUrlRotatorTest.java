package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionStoredUrlRotatorTest {

    private static final class InMemoryUrlStore implements SessionDefinitionUrlStore {
        private String storedUrl;
        private int writeCount;

        InMemoryUrlStore(String storedUrl) {
            this.storedUrl = storedUrl;
        }

        @Override
        public String getStoredUrl() {
            return storedUrl;
        }

        @Override
        public void setStoredUrl(String url) {
            storedUrl = url;
            writeCount++;
        }
    }

    @Test
    public void currentAccessTokenFromSameHostIsPersistedIntoTheStoredUrl() {
        InMemoryUrlStore store = new InMemoryUrlStore("https://console.example.test:9443/a.json?k=OLD");
        SessionDefinitionStoredUrlRotator rotator = new SessionDefinitionStoredUrlRotator(store);

        String fetchStartStoredUrl = rotator.onFetchStarted(store.storedUrl);

        rotator.onCurrentAccessTokenReceived("https://console.example.test:9443/b.json", "NEW",
            fetchStartStoredUrl);

        Assert.assertEquals("https://console.example.test:9443/a.json?k=NEW", store.storedUrl);
        Assert.assertEquals(1, store.writeCount);
    }

    @Test
    public void staleResponseDoesNotReplaceNewerStoredUrlOnTheSameHost() {
        String[][] fetchStartStoredUrlAndResponse = {
            {"https://console.example.test:9443/a.json?k=OLD",
                "https://console.example.test:9443/a.json?k=NEW",
                "https://console.example.test:9443/a.json?k=OLD", "OLD"},
            {"https://console.example.test:9443/a.json?k=OLD",
                "https://console.example.test:9443/a.json?k=NEW",
                "https://console.example.test:9443/b.json", "NEW"},
            {"https://console.example.test:9443/old.json",
                "https://console.example.test:9443/new.json?k=NEW",
                "https://console.example.test:9443/old.json", "OLD"},
            {"https://console.example.test:9443/a.json?view=old",
                "https://console.example.test:9443/a.json?k=NEW&view=new",
                "https://console.example.test:9443/a.json?view=old", "OLD"},
        };
        for (String[] testCase : fetchStartStoredUrlAndResponse) {
            InMemoryUrlStore store = new InMemoryUrlStore(testCase[0]);
            SessionDefinitionStoredUrlRotator rotator = new SessionDefinitionStoredUrlRotator(store);

            String fetchStartStoredUrl = rotator.onFetchStarted(testCase[0]);
            store.setStoredUrl(testCase[1]);
            int writesBeforeResponse = store.writeCount;

            rotator.onCurrentAccessTokenReceived(testCase[2], testCase[3], fetchStartStoredUrl);

            Assert.assertEquals(testCase[1], store.storedUrl);
            Assert.assertEquals(writesBeforeResponse, store.writeCount);
        }
    }

    @Test
    public void unchangedOrForeignResponsesDoNotWriteTheStore() {
        String[][] storedResponseAndToken = {
            {"https://console.example.test:9443/a.json?k=SAME", "https://console.example.test:9443/a.json", "SAME"},
            {"https://console.example.test:9443/a.json?k=OLD", "https://other.example.test/a.json", "NEW"},
        };
        for (String[] testCase : storedResponseAndToken) {
            InMemoryUrlStore store = new InMemoryUrlStore(testCase[0]);

            new SessionDefinitionStoredUrlRotator(store).onCurrentAccessTokenReceived(testCase[1], testCase[2]);

            Assert.assertEquals("input " + testCase[0], 0, store.writeCount);
            Assert.assertEquals("input " + testCase[0], testCase[0], store.storedUrl);
        }
    }
}
