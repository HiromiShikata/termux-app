package com.termux.app.screenoff;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

public final class ScreenOffEventRequest {

    private final String mUrl;
    private final Map<String, String> mHeaders;
    private final String mBody;

    private ScreenOffEventRequest(String url, Map<String, String> headers, String body) {
        mUrl = url;
        mHeaders = headers;
        mBody = body;
    }

    public static ScreenOffEventRequest build(ScreenOffReceiverConfig config, long epochMillis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer " + config.getBearerToken());
        headers.put("Content-Type", "application/json");
        String body = "{\"event\":\"screen_off\",\"device_timestamp_utc\":\""
            + format.format(new Date(epochMillis)) + "\"}";
        return new ScreenOffEventRequest(config.getEndpointUrl(),
            Collections.unmodifiableMap(headers), body);
    }

    public String getUrl() {
        return mUrl;
    }

    public Map<String, String> getHeaders() {
        return mHeaders;
    }

    public String getBody() {
        return mBody;
    }
}
