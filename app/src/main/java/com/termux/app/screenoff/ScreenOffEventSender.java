package com.termux.app.screenoff;

import com.termux.app.voiceconsole.ConsoleAccessTokenHeader;
import com.termux.app.voiceconsole.VoiceConsoleEndpoint;

import java.io.IOException;
import java.util.Map;
import java.util.function.Supplier;

public class ScreenOffEventSender {

    private final ScreenOffHttpClient mClient;
    private final Supplier<String> mSessionDefinitionUrlSupplier;
    private ScreenOffReceiverConfig mCachedConfig;

    public ScreenOffEventSender(ScreenOffHttpClient client, Supplier<String> sessionDefinitionUrlSupplier) {
        mClient = client;
        mSessionDefinitionUrlSupplier = sessionDefinitionUrlSupplier;
    }

    public void send(long epochMillis) throws IOException {
        ScreenOffReceiverConfig config = getConfig();
        int status = mClient.postEvent(ScreenOffEventRequest.build(config, epochMillis));
        if (status == 401) {
            mCachedConfig = null;
            config = getConfig();
            status = mClient.postEvent(ScreenOffEventRequest.build(config, epochMillis));
        }
        if (status < 200 || status >= 300) {
            throw new IOException("screen-off receiver returned HTTP status " + status);
        }
    }

    private ScreenOffReceiverConfig getConfig() throws IOException {
        if (mCachedConfig != null) {
            return mCachedConfig;
        }
        VoiceConsoleEndpoint endpoint = ScreenOffReceiverConfigUrl.resolve(
            mSessionDefinitionUrlSupplier.get());
        Map<String, String> headers = ConsoleAccessTokenHeader.requestHeadersFor(endpoint.getAccessToken());
        mCachedConfig = ScreenOffReceiverConfig.parse(mClient.fetchConfig(endpoint.getUrl(), headers));
        return mCachedConfig;
    }
}
