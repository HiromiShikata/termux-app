package com.termux.app.screenoff;

import java.io.IOException;
import java.util.Map;

public interface ScreenOffHttpClient {
    String fetchConfig(String url, Map<String, String> headers) throws IOException;
    int postEvent(ScreenOffEventRequest request) throws IOException;
}
