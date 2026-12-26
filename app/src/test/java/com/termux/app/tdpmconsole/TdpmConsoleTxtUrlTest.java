package com.termux.app.tdpmconsole;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TdpmConsoleTxtUrlTest {

    @Test
    public void buildsEndpointFromStoredUrlTable() {
        Object[][] cases = {
                {"https://host:8443/any/path.json?k=TOKEN&other=value#fragment", "https://host:8443/tdpm.txt?k=TOKEN"},
                {"https://host/any/path.json?k=TOKEN", "https://host/tdpm.txt?k=TOKEN"},
                {"http://127.0.0.1:47631/console.json?k=TOKEN", "http://127.0.0.1:47631/tdpm.txt?k=TOKEN"},
                {"https://host/any/path.json?other=value&k=TOKEN#fragment", "https://host/tdpm.txt?k=TOKEN"},
                {"https://host/any/path.json?other=value", null},
                {"https://host/any/path.json?k=", null},
                {null, null},
                {"", null},
                {"not a URL", null}
        };

        for (Object[] testCase : cases) {
            assertEquals(testCase[1], TdpmConsoleTxtUrl.fromStoredSessionDefinitionUrl((String) testCase[0]));
        }
    }
}
