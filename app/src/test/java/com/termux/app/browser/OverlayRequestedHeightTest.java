package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;

public class OverlayRequestedHeightTest {

    @Test
    public void resolvesRememberedHeightOnlyForAnUnreliableLayout() {
        OverlayRequestedHeight requestedHeight = new OverlayRequestedHeight();
        requestedHeight.remember(false, 700);

        Assert.assertEquals(700, requestedHeight.resolve(true, 400));
        Assert.assertEquals(400, requestedHeight.resolve(false, 400));
    }

    @Test
    public void resolvesRememberedHeightForAnUnreliableLayout() {
        OverlayRequestedHeight requestedHeight = new OverlayRequestedHeight();
        requestedHeight.remember(false, 700);

        Assert.assertEquals(700, requestedHeight.resolve(true, 400));
    }

    @Test
    public void ignoresInvalidMeasurementsAndUsesTheMeasuredHeightUntilRemembered() {
        OverlayRequestedHeight requestedHeight = new OverlayRequestedHeight();

        requestedHeight.remember(true, 700);
        Assert.assertEquals(400, requestedHeight.resolve(true, 400));

        requestedHeight.remember(false, 0);
        Assert.assertEquals(400, requestedHeight.resolve(true, 400));

        requestedHeight.remember(false, 700);
        Assert.assertEquals(700, requestedHeight.resolve(true, 400));
    }
}
