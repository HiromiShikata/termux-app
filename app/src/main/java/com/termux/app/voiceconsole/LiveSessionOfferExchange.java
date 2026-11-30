package com.termux.app.voiceconsole;

import com.termux.app.consoleurl.InsecureConsoleUrlException;

import java.io.IOException;

public final class LiveSessionOfferExchange {

    static final String NETWORK_ERROR_REASON = "network_error";

    private final LiveSessionHttpClient mClient;

    public LiveSessionOfferExchange(LiveSessionHttpClient client) {
        mClient = client;
    }

    public LiveSessionAnswer exchange(VoiceConsoleEndpoint endpoint, String offerSdp) {
        try {
            LiveSessionHttpResponse response = mClient.post(endpoint, offerSdp);
            return LiveSessionAnswer.fromHttpResponse(response.getStatusCode(), response.getBody());
        } catch (IOException networkFailure) {
            if (networkFailure instanceof InsecureConsoleUrlException) {
                return LiveSessionAnswer.failed(networkFailure.getMessage());
            }
            if (networkFailure instanceof com.termux.app.voiceconsole.InsecureConsoleUrlException) {
                return LiveSessionAnswer.failed(networkFailure.getMessage());
            }
            return LiveSessionAnswer.failed(NETWORK_ERROR_REASON);
        }
    }
}
