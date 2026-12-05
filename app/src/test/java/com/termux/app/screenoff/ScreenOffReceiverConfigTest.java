package com.termux.app.screenoff;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ScreenOffReceiverConfigTest {

    @Test
    public void parseAcceptsVersionOneAndExposesItsFields() {
        ScreenOffReceiverConfig config = ScreenOffReceiverConfig.parse(
            "{\"version\":1,\"endpointUrl\":\"https://console.example.com:59443/api/screen-off\","
                + "\"bearerToken\":\"bearer-token\"}");

        assertEquals("https://console.example.com:59443/api/screen-off", config.getEndpointUrl());
        assertEquals("bearer-token", config.getBearerToken());
    }

    @Test
    public void parseAcceptsLoopbackHttpEndpoints() {
        assertEquals("http://127.0.0.1:59443/api/screen-off",
            ScreenOffReceiverConfig.parse(
                "{\"version\":1,\"endpointUrl\":\"http://127.0.0.1:59443/api/screen-off\","
                    + "\"bearerToken\":\"token\"}").getEndpointUrl());
        assertEquals("http://localhost/api/screen-off",
            ScreenOffReceiverConfig.parse(
                "{\"version\":1,\"endpointUrl\":\"http://localhost/api/screen-off\","
                    + "\"bearerToken\":\"token\"}").getEndpointUrl());
    }

    @Test
    public void parseRejectsInvalidConfigTable() {
        String[] invalid = {
            "{\"version\":2,\"endpointUrl\":\"https://example.com\",\"bearerToken\":\"token\"}",
            "{\"version\":1,\"bearerToken\":\"token\"}",
            "{\"version\":1,\"endpointUrl\":\"   \",\"bearerToken\":\"token\"}",
            "{\"version\":1,\"endpointUrl\":\"https://example.com\"}",
            "{\"version\":1,\"endpointUrl\":\"https://example.com\",\"bearerToken\":\" \"}",
            "{\"version\":1,\"endpointUrl\":\"http://example.com/api\",\"bearerToken\":\"token\"}",
            "not-json"
        };
        for (String json : invalid) {
            assertThrows("json " + json, IllegalArgumentException.class,
                () -> ScreenOffReceiverConfig.parse(json));
        }
    }
}
