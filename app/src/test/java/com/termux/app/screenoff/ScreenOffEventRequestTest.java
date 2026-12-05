package com.termux.app.screenoff;

import static org.junit.Assert.assertEquals;

import java.text.SimpleDateFormat;
import java.util.Map;
import java.util.TimeZone;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ScreenOffEventRequestTest {

    @Test
    public void buildCreatesTheExactUtcJsonAndHeaders() {
        ScreenOffReceiverConfig config = ScreenOffReceiverConfig.parse(
            "{\"version\":1,\"endpointUrl\":\"https://console.example.com:59443/api/screen-off\","
                + "\"bearerToken\":\"bearer-token\"}");
        long epochMillis = 1764950692000L;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        String timestamp = format.format(epochMillis);

        ScreenOffEventRequest request = ScreenOffEventRequest.build(config, epochMillis);

        assertEquals("https://console.example.com:59443/api/screen-off", request.getUrl());
        Map<String, String> headers = request.getHeaders();
        assertEquals("Bearer bearer-token", headers.get("Authorization"));
        assertEquals("application/json", headers.get("Content-Type"));
        assertEquals("{\"event\":\"screen_off\",\"device_timestamp_utc\":\""
            + timestamp + "\"}", request.getBody());
        assertEquals("2025-12-05T16:04:52Z", timestamp);
    }
}
