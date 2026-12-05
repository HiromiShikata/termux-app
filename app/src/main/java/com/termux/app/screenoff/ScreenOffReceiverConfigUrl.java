package com.termux.app.screenoff;

import com.termux.app.consoleurl.ConsoleUrlTransportPolicy;
import com.termux.app.voiceconsole.VoiceConsoleEndpoint;
import com.termux.app.voiceconsole.VoiceConsoleEndpointUrl;

import java.net.MalformedURLException;
import java.net.URL;
import java.io.IOException;

public final class ScreenOffReceiverConfigUrl {

    private static final String CONFIG_PATH = "/in-tmux-by-human/screen-off-receiver.json";

    private ScreenOffReceiverConfigUrl() {
    }

    public static VoiceConsoleEndpoint resolve(String sessionDefinitionUrl) {
        try {
            ConsoleUrlTransportPolicy.requireHttpsOrLoopback(sessionDefinitionUrl);
        } catch (IOException insecureUrl) {
            throw new IllegalArgumentException("the session definition URL is insecure", insecureUrl);
        }
        VoiceConsoleEndpoint voiceEndpoint = VoiceConsoleEndpointUrl.resolve(sessionDefinitionUrl);
        if (voiceEndpoint.getAccessToken() == null || voiceEndpoint.getAccessToken().isEmpty()) {
            throw new IllegalArgumentException("the session definition URL has no k access token");
        }
        try {
            URL voiceUrl = new URL(voiceEndpoint.getUrl());
            return new VoiceConsoleEndpoint(
                voiceUrl.getProtocol() + "://" + voiceUrl.getAuthority() + CONFIG_PATH,
                voiceEndpoint.getAccessToken());
        } catch (MalformedURLException malformedUrl) {
            throw new IllegalArgumentException("the session definition URL is invalid", malformedUrl);
        }
    }
}
