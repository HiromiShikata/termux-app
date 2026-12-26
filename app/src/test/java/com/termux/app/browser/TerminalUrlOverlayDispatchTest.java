package com.termux.app.browser;

import java.util.ArrayList;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

public class TerminalUrlOverlayDispatchTest {

    @Test
    public void dispatchesEachEffectKindToOnlyItsDefinedActions() {
        String url = "https://example.com/dispatch";
        Object[][] cases = {
            {TerminalUrlOverlayEffect.openCustomTab(url), "open:" + url},
            {TerminalUrlOverlayEffect.showOverlay(), "show"},
            {TerminalUrlOverlayEffect.requestOverlayPermission(), "request"},
            {TerminalUrlOverlayEffect.hideOverlay(), "hide"},
            {TerminalUrlOverlayEffect.none(), ""}
        };

        for (Object[] testCase : cases) {
            RecordingActions actions = new RecordingActions();
            new TerminalUrlOverlayDispatch(actions).apply(
                (TerminalUrlOverlayEffect) testCase[0]);

            Assert.assertEquals(testCase[1], String.join(",", actions.calls));
        }
    }

    private static final class RecordingActions implements TerminalUrlOverlayDispatch.Actions {
        final List<String> calls = new ArrayList<>();

        @Override
        public void openCustomTab(String url) {
            calls.add("open:" + url);
        }

        @Override
        public void showOverlay() {
            calls.add("show");
        }

        @Override
        public void requestOverlayPermission() {
            calls.add("request");
        }

        @Override
        public void hideOverlay() {
            calls.add("hide");
        }

    }
}
