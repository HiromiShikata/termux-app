package com.termux.app.browser;

import org.junit.Assert;
import org.junit.Test;

public class TerminalUrlOverlayStateTest {

    @Test
    public void returnsTapEffectForOverlayPermissionState() {
        Object[][] cases = {
            {true, TerminalUrlOverlayEffect.Kind.OPEN_CUSTOM_TAB, "https://one.example"},
            {false, TerminalUrlOverlayEffect.Kind.REQUEST_OVERLAY_PERMISSION, null}
        };

        for (Object[] testCase : cases) {
            TerminalUrlOverlayState state = new TerminalUrlOverlayState();
            TerminalUrlOverlayEffect effect = state.onUrlTapped("https://one.example", (Boolean) testCase[0]);
            Assert.assertEquals(testCase[1], effect.getKind());
            Assert.assertEquals(testCase[2], effect.getUrl());
        }
    }

    @Test
    public void opensTheLatestPendingUrlWhenPermissionIsGranted() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        state.onUrlTapped("https://old.example", false);
        state.onUrlTapped("https://new.example", false);

        TerminalUrlOverlayEffect effect = state.onActivityResumed(true);

        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.OPEN_CUSTOM_TAB,
            effect.getKind());
        Assert.assertEquals("https://new.example", effect.getUrl());
    }

    @Test
    public void clearsPendingUrlWhenPermissionIsStillMissingOnResume() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        state.onUrlTapped("https://pending.example", false);

        TerminalUrlOverlayEffect firstResume = state.onActivityResumed(false);
        TerminalUrlOverlayEffect resumeWithoutPendingUrl = state.onActivityResumed(true);

        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.NONE, firstResume.getKind());
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY,
            resumeWithoutPendingUrl.getKind());
        Assert.assertNull(resumeWithoutPendingUrl.getUrl());
    }

    @Test
    public void laterGrantAfterDeclinedResumeDoesNotOpenTheOldUrl() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        state.onUrlTapped("https://declined.example", false);
        state.onActivityResumed(false);

        TerminalUrlOverlayEffect laterGrant = state.onActivityResumed(true);
        Assert.assertNotEquals(TerminalUrlOverlayEffect.Kind.OPEN_CUSTOM_TAB,
            laterGrant.getKind());
        Assert.assertNull(laterGrant.getUrl());

        TerminalUrlOverlayEffect newTap = state.onUrlTapped("https://new.example", true);
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.OPEN_CUSTOM_TAB, newTap.getKind());
        Assert.assertEquals("https://new.example", newTap.getUrl());
    }

    @Test
    public void tabHiddenHidesOverlayAndTabShownShowsItAgain() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        state.onUrlTapped("https://tab.example", true);
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY,
            state.onTabHidden().getKind());
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.SHOW_OVERLAY,
            state.onTabShown(true).getKind());
    }

    @Test
    public void activityResumeHidesOverlayWhileTheTabIsStillOpen() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        state.onUrlTapped("https://tab.example", true);

        TerminalUrlOverlayEffect resume = state.onActivityResumed(true);
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY, resume.getKind());
        Assert.assertNull(resume.getUrl());
    }

    @Test
    public void activityResumeHidesOverlayAfterTabShownWithoutTapState() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        state.onTabShown(true);

        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY,
            state.onActivityResumed(true).getKind());
    }

    @Test
    public void activityResumeHidesOverlayOnceTheTabIsHidden() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        state.onUrlTapped("https://tab.example", true);
        state.onTabHidden();

        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY,
            state.onActivityResumed(true).getKind());
    }

    @Test
    public void activityResumeHidesOverlayWhenNoTabWasEverOpened() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();

        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY,
            state.onActivityResumed(true).getKind());
    }

    @Test
    public void onlyTabLeavingScreenInputsHideAShownOverlay() {
        TerminalUrlOverlayState state = new TerminalUrlOverlayState();
        state.onTabShown(true);

        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.OPEN_CUSTOM_TAB,
            state.onUrlTapped("https://again.example", true).getKind());
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.REQUEST_OVERLAY_PERMISSION,
            state.onUrlTapped("https://permission.example", false).getKind());
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.SHOW_OVERLAY,
            state.onTabShown(true).getKind());
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.NONE,
            state.onActivityResumed(false).getKind());

        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY,
            state.onTabHidden().getKind());
        Assert.assertEquals(TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY,
            state.onActivityResumed(true).getKind());
    }

    @Test
    public void activityResumeAppliesCustomTabVisibilityAndWindowSharing() {
        Object[][] cases = {
            {true, true, true, false, TerminalUrlOverlayEffect.Kind.NONE, null},
            {true, false, true, false, TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY, null},
            {true, true, false, false, TerminalUrlOverlayEffect.Kind.HIDE_OVERLAY, null},
            {true, true, false, true, TerminalUrlOverlayEffect.Kind.OPEN_CUSTOM_TAB,
                "https://pending.example"},
            {false, true, true, true, TerminalUrlOverlayEffect.Kind.NONE, null}
        };

        for (Object[] testCase : cases) {
            TerminalUrlOverlayState state = new TerminalUrlOverlayState();
            if ((Boolean) testCase[2])
                state.onTabShown(true);
            if ((Boolean) testCase[3])
                state.onUrlTapped("https://pending.example", false);

            TerminalUrlOverlayEffect effect = state.onActivityResumed(
                (Boolean) testCase[0], (Boolean) testCase[1]);

            Assert.assertEquals(testCase[4], effect.getKind());
            Assert.assertEquals(testCase[5], effect.getUrl());
        }
    }
}
