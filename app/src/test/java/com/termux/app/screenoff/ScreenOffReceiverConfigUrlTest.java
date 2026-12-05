package com.termux.app.screenoff;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.termux.app.voiceconsole.VoiceConsoleEndpoint;

import org.junit.Test;

public class ScreenOffReceiverConfigUrlTest {

    @Test
    public void resolveReplacesThePathAndPreservesConsoleAuthority() {
        String[][] cases = {
            {"https://console.example.com:9980/in-tmux-by-human/index.v3.json?k=test-token",
                "https://console.example.com:9980/in-tmux-by-human/screen-off-receiver.json", "test-token"},
            {"https://console.example.com/in-tmux-by-human/old.json?k=a%2Bb%26c",
                "https://console.example.com/in-tmux-by-human/screen-off-receiver.json", "a+b&c"},
            {"https://console.example.com/path?x=old&k=token%21&y=old",
                "https://console.example.com/in-tmux-by-human/screen-off-receiver.json", "token!"},
            {"https://console.example.com:9980/console?k=test-token",
                "https://console.example.com:9980/in-tmux-by-human/screen-off-receiver.json", "test-token"},
            {"http://127.0.0.1:9980/console?k=test-token",
                "http://127.0.0.1:9980/in-tmux-by-human/screen-off-receiver.json", "test-token"},
            {"http://localhost:9980/console?k=test-token",
                "http://localhost:9980/in-tmux-by-human/screen-off-receiver.json", "test-token"}
        };
        for (String[] testCase : cases) {
            VoiceConsoleEndpoint endpoint = ScreenOffReceiverConfigUrl.resolve(testCase[0]);
            assertEquals(testCase[1], endpoint.getUrl());
            assertEquals(testCase[2], endpoint.getAccessToken());
        }
    }

    @Test
    public void resolveRejectsInvalidSessionDefinitionUrls() {
        String[] invalid = {null, "", "   ", "relative/path", "/relative", "file:///tmp/session",
            "https:///session", "https://console.example.com/session", "https://console.example.com/session?k=%ZZ",
            "http://console.example.com:9980/console?k=test-token"};
        for (String input : invalid) {
            assertThrows("input " + input, IllegalArgumentException.class,
                () -> ScreenOffReceiverConfigUrl.resolve(input));
        }
    }

    @Test
    public void resolveRejectsTokensThatCannotBeSentInAHeader() {
        assertThrows(IllegalArgumentException.class,
            () -> ScreenOffReceiverConfigUrl.resolve("https://console.example.com/session?k=a%0Ab"));
        assertThrows(IllegalArgumentException.class,
            () -> ScreenOffReceiverConfigUrl.resolve("https://console.example.com/session?k=%E3%81%82"));
    }
}
