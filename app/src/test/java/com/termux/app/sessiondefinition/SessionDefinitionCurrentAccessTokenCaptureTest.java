package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

public class SessionDefinitionCurrentAccessTokenCaptureTest {

    @Test
    public void takeReturnsLastCapturedTokenAndClearsIt() {
        SessionDefinitionCurrentAccessTokenCapture capture = new SessionDefinitionCurrentAccessTokenCapture();

        capture.onCurrentAccessTokenReceived("https://console.test/one?k=one", "first");
        capture.onCurrentAccessTokenReceived("https://console.test/two?k=two", "last");

        Assert.assertEquals("last", capture.takeCurrentAccessToken());
        Assert.assertNull(capture.takeCurrentAccessToken());
    }

    @Test
    public void emptyTokenIsStillCaptured() {
        SessionDefinitionCurrentAccessTokenCapture capture = new SessionDefinitionCurrentAccessTokenCapture();

        capture.onCurrentAccessTokenReceived("https://console.test/index?k=old", "");

        Assert.assertEquals("", capture.takeCurrentAccessToken());
        Assert.assertNull(capture.takeCurrentAccessToken());
    }
}
