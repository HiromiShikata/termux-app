package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionUrlTagTokenTest {

    @Test
    public void returnsKnownSha256PrefixForKAndEmptyWhenAbsentOrMalformed() {
        Assert.assertEquals("348e9df2", SessionDefinitionUrlTagToken.sha256Prefix(
            "https://console.test:9443/index.v4.json?k=new-token"));
        Assert.assertEquals("", SessionDefinitionUrlTagToken.sha256Prefix("https://console.test/index.v4.json"));
        Assert.assertEquals("", SessionDefinitionUrlTagToken.sha256Prefix("not a URL"));
    }
}
