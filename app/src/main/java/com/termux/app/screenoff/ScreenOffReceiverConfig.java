package com.termux.app.screenoff;

import com.termux.app.consoleurl.ConsoleUrlTransportPolicy;

import java.io.IOException;
import java.net.URL;

import org.json.JSONException;
import org.json.JSONObject;

public final class ScreenOffReceiverConfig {

    private final String mEndpointUrl;
    private final String mBearerToken;

    private ScreenOffReceiverConfig(String endpointUrl, String bearerToken) {
        mEndpointUrl = endpointUrl;
        mBearerToken = bearerToken;
    }

    public static ScreenOffReceiverConfig parse(String json) {
        try {
            JSONObject object = new JSONObject(json);
            if (object.optInt("version", -1) != 1) {
                throw new IllegalArgumentException("unsupported screen-off receiver config version");
            }
            String endpointUrl = object.optString("endpointUrl", "").trim();
            String bearerToken = object.optString("bearerToken", "").trim();
            if (endpointUrl.isEmpty() || bearerToken.isEmpty()) {
                throw new IllegalArgumentException("screen-off receiver config has a blank field");
            }
            try {
                URL parsedUrl = new URL(endpointUrl);
                if (!"http".equalsIgnoreCase(parsedUrl.getProtocol())
                    && !"https".equalsIgnoreCase(parsedUrl.getProtocol())) {
                    throw new IllegalArgumentException("screen-off receiver endpoint URL has an unsupported protocol");
                }
                ConsoleUrlTransportPolicy.requireHttpsOrLoopback(endpointUrl);
            } catch (IOException insecureUrl) {
                throw new IllegalArgumentException("screen-off receiver endpoint URL is insecure", insecureUrl);
            }
            return new ScreenOffReceiverConfig(endpointUrl, bearerToken);
        } catch (JSONException invalidJson) {
            throw new IllegalArgumentException("screen-off receiver config is invalid JSON", invalidJson);
        }
    }

    public String getEndpointUrl() {
        return mEndpointUrl;
    }

    public String getBearerToken() {
        return mBearerToken;
    }
}
