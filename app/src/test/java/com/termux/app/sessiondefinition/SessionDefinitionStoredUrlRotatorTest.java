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

        new SessionDefinitionStoredUrlRotator(store)
            .onCurrentAccessTokenReceived("https://console.example.test:9443/b.json", "NEW");

        Assert.assertEquals("https://console.example.test:9443/a.json?k=NEW", store.storedUrl);
        Assert.assertEquals(1, store.writeCount);
    }

    @Test
    public void staleResponseDoesNotReplaceNewerStoredUrlOnTheSameHost() {
        String[][] storedAndResponseUrls = {
            {"https://console.example.test:9443/new.json?k=NEW",
                "https://console.example.test:9443/old.json"},
            {"https://console.example.test:9443/a.json?k=NEW&view=new",
                "https://console.example.test:9443/a.json?view=old"},
        };
        for (String[] testCase : storedAndResponseUrls) {
            InMemoryUrlStore store = new InMemoryUrlStore(testCase[0]);

            new SessionDefinitionStoredUrlRotator(store)
                .onCurrentAccessTokenReceived(testCase[1], "OLD");

            Assert.assertEquals(testCase[0], store.storedUrl);
            Assert.assertEquals(0, store.writeCount);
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
