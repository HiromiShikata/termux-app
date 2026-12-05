package com.termux.app.voiceconsole;

import com.termux.app.consoleurl.InsecureConsoleUrlException;
import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;

public class HttpUrlLiveSessionHttpClientTest {

    private static final String ACCESS_TOKEN = "voice-console-test-token";
    private final HttpUrlLiveSessionHttpClient client = new HttpUrlLiveSessionHttpClient();

    @Test
    public void refusesNonLoopbackHttpEndpointBeforeConnection() {
        IOException failure = Assert.assertThrows(IOException.class, () -> client.post(
            new VoiceConsoleEndpoint(
                "http://example.invalid/api/live/sessions", ACCESS_TOKEN), "offer"));

        Assert.assertEquals(InsecureConsoleUrlException.class, failure.getClass());
        Assert.assertFalse(failure.getMessage().contains(ACCESS_TOKEN));
    }

    @Test
    public void loopbackHttpEndpointIsNotRefusedByTransportPolicy() {
        IOException failure = Assert.assertThrows(IOException.class, () -> client.post(
            new VoiceConsoleEndpoint("http://127.0.0.1:1/api/live/sessions", ACCESS_TOKEN),
            "offer"));

        Assert.assertNotEquals(InsecureConsoleUrlException.class, failure.getClass());
    }

    @Test
    public void nonHttpLoopbackEndpointReportsAnIOException() {
        IOException failure = Assert.assertThrows(IOException.class, () -> client.post(
            new VoiceConsoleEndpoint("ftp://localhost/definition", ACCESS_TOKEN), "offer"));

        Assert.assertTrue(failure.getMessage().contains("HTTP"));
    }
}
