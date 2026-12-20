package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionUrlTagTargetPolicyTest {

    @Test
    public void acceptsOnlyTheSameEndpointAndNonKQueryParameters() {
        String stored = SessionDefinitionUrlTagTestSupport.STORED_URL;
        String[] accepted = {
            SessionDefinitionUrlTagTestSupport.CANDIDATE_URL,
            "HTTPS://CONSOLE.TEST:9443/in-tmux-by-human/index.v4.json?k=next&mode=prod",
        };
        for (String candidate : accepted) {
            Assert.assertTrue(candidate, SessionDefinitionUrlTagTargetPolicy.acceptsCandidate(stored, candidate));
        }
    }

    @Test
    public void rejectsEveryEndpointAndInputViolation() {
        String stored = SessionDefinitionUrlTagTestSupport.STORED_URL;
        String[] rejected = {
            "https://other.test:9443/in-tmux-by-human/index.v4.json?k=next&mode=prod",
            "https://console.test:9444/in-tmux-by-human/index.v4.json?k=next&mode=prod",
            "https://console.test:9443/other/index.v4.json?k=next&mode=prod",
            "http://console.test:9443/in-tmux-by-human/index.v4.json?k=next&mode=prod",
            "https://user:password@console.test:9443/in-tmux-by-human/index.v4.json?k=next&mode=prod",
            "https://console.test:9443/in-tmux-by-human/index.v4.json?k=next&mode=prod#fragment",
            "https://console.test:9443/in-tmux-by-human/index.v4.json?k=&mode=prod",
            "https://console.test:9443/in-tmux-by-human/index.v4.json?mode=prod",
            "https://console.test:9443/in-tmux-by-human/index.v4.json?k=next&mode=dev",
            "https://console.test:9443/in-tmux-by-human/index.v4.json?k=next&mode=prod&extra=yes",
            null,
            "",
            "   ",
            "not a URL"
        };
        for (String candidate : rejected) {
            Assert.assertFalse(String.valueOf(candidate), SessionDefinitionUrlTagTargetPolicy.acceptsCandidate(stored, candidate));
        }
    }
}
