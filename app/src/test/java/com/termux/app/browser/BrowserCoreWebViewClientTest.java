package com.termux.app.browser;

import android.content.Context;
import android.net.Uri;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.settingslink.SettingsLinkReleasePage;
import com.termux.app.settingslink.SettingsLinkRouter;
import com.termux.app.settingslink.SettingsLinkTarget;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
public class BrowserCoreWebViewClientTest {

    private static final String PROJECT_BOARD_URL =
        "https://github.com/orgs/example/projects/12";

    private static final class RecordingWebView extends WebView {

        final List<String> injectedScripts = new ArrayList<>();
        int goBackCalls;
        int clearHistoryCalls;
        final List<String> loadedUrls = new ArrayList<>();
        boolean canGoBackValue;

        RecordingWebView(Context context) {
            super(context);
        }

        @Override
        public void evaluateJavascript(String script, @Nullable ValueCallback<String> resultCallback) {
            injectedScripts.add(script);
        }

        @Override
        public void goBack() {
            goBackCalls++;
        }

        @Override
        public boolean canGoBack() {
            return canGoBackValue;
        }

        @Override
        public void clearHistory() {
            clearHistoryCalls++;
        }

        @Override
        public void loadUrl(String url) {
            loadedUrls.add(url);
        }

        boolean injectedMobileViewport() {
            return injectedScripts.contains(BrowserMobileViewport.INJECTION_SCRIPT);
        }

        boolean injectedDesktopViewport() {
            return injectedScripts.contains(BrowserDesktopViewport.INJECTION_SCRIPT);
        }
    }

    private static final class RecordingHost implements BrowserCoreWebViewClient.Host {

        BrowserViewMode viewMode = BrowserViewMode.MOBILE;
        boolean injectMobileViewport = true;
        boolean pageFinishedHandled;
        boolean renderProcessGoneHandled = true;
        final List<String> events = new ArrayList<>();
        final List<String> externalBrowserUrls = new ArrayList<>();
        final List<String> nativeAppUrls = new ArrayList<>();
        boolean matchingNativeAppInstalled;

        @NonNull
        @Override
        public BrowserViewMode getViewMode() {
            return viewMode;
        }

        @Override
        public boolean shouldInjectMobileViewport() {
            return injectMobileViewport;
        }

        @Override
        public void onPageStarted(@NonNull WebView view, @Nullable String url) {
            events.add("started:" + url);
        }

        @Override
        public void onPageCommitVisible(@NonNull WebView view, @Nullable String url) {
            events.add("commit:" + url);
        }

        @Override
        public boolean onPageFinished(@NonNull WebView view, @Nullable String url) {
            events.add("finished:" + url);
            return pageFinishedHandled;
        }

        @Override
        public void onVisitedHistoryUpdated(@NonNull WebView view, @Nullable String url, boolean isReload) {
            events.add("history:" + url + ":" + isReload);
        }

        @Override
        public void onMainFrameError(@NonNull WebView view) {
            events.add("error");
        }

        @Override
        public boolean onRenderProcessGone(@NonNull WebView view, boolean didCrash) {
            events.add("renderProcessGone:" + didCrash);
            return renderProcessGoneHandled;
        }

        @Override
        public void openInExternalBrowser(@NonNull String url) {
            externalBrowserUrls.add(url);
        }

        @Override
        public boolean openInMatchingNativeApp(@NonNull String url) {
            nativeAppUrls.add(url);
            return matchingNativeAppInstalled;
        }
    }

    private static final class ThrowingHost implements BrowserCoreWebViewClient.Host {

        @NonNull
        @Override
        public BrowserViewMode getViewMode() {
            throw new IllegalStateException("boom");
        }

        @Override
        public boolean shouldInjectMobileViewport() {
            throw new IllegalStateException("boom");
        }

        @Override
        public void onPageStarted(@NonNull WebView view, @Nullable String url) {
            throw new IllegalStateException("boom");
        }

        @Override
        public void onPageCommitVisible(@NonNull WebView view, @Nullable String url) {
            throw new IllegalStateException("boom");
        }

        @Override
        public boolean onPageFinished(@NonNull WebView view, @Nullable String url) {
            throw new IllegalStateException("boom");
        }

        @Override
        public void onVisitedHistoryUpdated(@NonNull WebView view, @Nullable String url, boolean isReload) {
            throw new IllegalStateException("boom");
        }

        @Override
        public void onMainFrameError(@NonNull WebView view) {
            throw new IllegalStateException("boom");
        }

        @Override
        public boolean onRenderProcessGone(@NonNull WebView view, boolean didCrash) {
            throw new IllegalStateException("boom");
        }

        @Override
        public void openInExternalBrowser(@NonNull String url) {
            throw new IllegalStateException("boom");
        }

        @Override
        public boolean openInMatchingNativeApp(@NonNull String url) {
            throw new IllegalStateException("boom");
        }
    }

    private static final class SettingsLinkRecordingHost implements BrowserCoreWebViewClient.Host,
        SettingsLinkRouter.Host {

        final RecordingHost browserHost = new RecordingHost();
        final List<SettingsLinkTarget> openedTargets = new ArrayList<>();
        final List<String> malformedReasons = new ArrayList<>();
        SettingsLinkRouter settingsLinkRouter;

        SettingsLinkRecordingHost() {
            settingsLinkRouter = new SettingsLinkRouter(this, 100);
        }

        @NonNull
        @Override
        public BrowserViewMode getViewMode() {
            return browserHost.getViewMode();
        }

        @Override
        public boolean shouldInjectMobileViewport() {
            return browserHost.shouldInjectMobileViewport();
        }

        @Override
        public void onPageStarted(@NonNull WebView view, @Nullable String url) {
            browserHost.onPageStarted(view, url);
        }

        @Override
        public void onPageCommitVisible(@NonNull WebView view, @Nullable String url) {
            browserHost.onPageCommitVisible(view, url);
        }

        @Override
        public boolean onPageFinished(@NonNull WebView view, @Nullable String url) {
            return browserHost.onPageFinished(view, url);
        }

        @Override
        public void onVisitedHistoryUpdated(@NonNull WebView view, @Nullable String url, boolean isReload) {
            browserHost.onVisitedHistoryUpdated(view, url, isReload);
        }

        @Override
        public void onMainFrameError(@NonNull WebView view) {
            browserHost.onMainFrameError(view);
        }

        @Override
        public boolean onRenderProcessGone(@NonNull WebView view, boolean didCrash) {
            return browserHost.onRenderProcessGone(view, didCrash);
        }

        @Override
        public void openInExternalBrowser(@NonNull String url) {
            browserHost.openInExternalBrowser(url);
        }

        @Override
        public boolean openInMatchingNativeApp(@NonNull String url) {
            return browserHost.openInMatchingNativeApp(url);
        }

        @Override
        public SettingsLinkRouter getSettingsLinkRouter() {
            return settingsLinkRouter;
        }

        @Override
        public void openTarget(SettingsLinkTarget target, Map<String, String> parameters) {
            openedTargets.add(target);
        }

        @Override
        public void startAppUpdate() {
        }

        @Override
        public void reportMalformedLink(String url, String reason) {
            malformedReasons.add(reason);
        }
    }

    private static final class FakeWebResourceRequest implements WebResourceRequest {

        private final Uri mUrl;
        private final boolean mHasGesture;
        private final boolean mIsForMainFrame;

        FakeWebResourceRequest(String url, boolean hasGesture, boolean isForMainFrame) {
            this.mUrl = Uri.parse(url);
            this.mHasGesture = hasGesture;
            this.mIsForMainFrame = isForMainFrame;
        }

        @Override
        public Uri getUrl() {
            return mUrl;
        }

        @Override
        public boolean isForMainFrame() {
            return mIsForMainFrame;
        }

        @Override
        public boolean isRedirect() {
            return false;
        }

        @Override
        public boolean hasGesture() {
            return mHasGesture;
        }

        @Override
        public String getMethod() {
            return "GET";
        }

        @Override
        public Map<String, String> getRequestHeaders() {
            return Collections.emptyMap();
        }
    }

    private static FakeWebResourceRequest tappedLink(String url) {
        return new FakeWebResourceRequest(url, true, true);
    }

    private WebView newWebView() {
        return new WebView(RuntimeEnvironment.getApplication());
    }

    private RecordingWebView newRecordingWebView() {
        return new RecordingWebView(RuntimeEnvironment.getApplication());
    }

    @Test
    public void inheritsHttpAuthHandling() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new RecordingHost());
        Assert.assertTrue(client instanceof BrowserHttpAuthWebViewClient);
    }

    @Test
    public void pageStartedDelegatesToHost() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        client.onPageStarted(newWebView(), "https://example.com/", null);
        Assert.assertTrue(host.events.contains("started:https://example.com/"));
    }

    @Test
    public void pageCommitVisibleDelegatesToHost() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        client.onPageCommitVisible(newWebView(), "https://example.com/");
        Assert.assertTrue(host.events.contains("commit:https://example.com/"));
    }

    @Test
    public void pageFinishedDelegatesToHost() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        client.onPageFinished(newWebView(), "https://example.com/");
        Assert.assertTrue(host.events.contains("finished:https://example.com/"));
    }

    @Test
    public void visitedHistoryUpdateDelegatesToHost() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        client.doUpdateVisitedHistory(newWebView(), "https://example.com/page", true);
        Assert.assertTrue(host.events.contains("history:https://example.com/page:true"));
    }

    @Test
    public void mainFrameErrorIsForwardedForDeprecatedCallback() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        client.onReceivedError(newWebView(), -2, "net error", "https://example.com/");
        Assert.assertTrue(host.events.contains("error"));
    }

    @Test
    @SuppressWarnings("deprecation")
    public void googleSignInHostStaysInWebView() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            "https://accounts.google.com/signin");
        Assert.assertFalse(overridden);
        Assert.assertTrue(host.externalBrowserUrls.isEmpty());
    }

    @Test
    @SuppressWarnings("deprecation")
    public void googleSheetsContentStaysInWebView() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            "https://docs.google.com/spreadsheets/d/abc/edit");
        Assert.assertFalse(overridden);
        Assert.assertTrue(host.externalBrowserUrls.isEmpty());
    }

    @Test
    @SuppressWarnings("deprecation")
    public void nonGoogleHostStaysInWebView() {
        RecordingHost host = new RecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            "https://example.com/page");
        Assert.assertFalse(overridden);
        Assert.assertTrue(host.externalBrowserUrls.isEmpty());
    }

    @Test
    public void aDriveLinkTheUserTappedOpensInTheMatchingNativeApp() {
        RecordingHost host = new RecordingHost();
        host.matchingNativeAppInstalled = true;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            tappedLink("https://drive.google.com/file/d/abc/view?usp=drivesdk"));
        Assert.assertTrue("a tapped Drive link must leave the in-app browser", overridden);
        Assert.assertTrue(host.nativeAppUrls.contains(
            "https://drive.google.com/file/d/abc/view?usp=drivesdk"));
    }

    @Test
    public void aTappedLinkStaysInTheBrowserWhenNoNativeAppTakesIt() {
        RecordingHost host = new RecordingHost();
        host.matchingNativeAppInstalled = false;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            tappedLink("https://drive.google.com/file/d/abc/view"));
        Assert.assertFalse("without an application to take it the link must load in the browser",
            overridden);
    }

    @Test
    public void aMainFrameNavigationReportingNoGestureStillReachesTheMatchingNativeApp() {
        RecordingHost host = new RecordingHost();
        host.matchingNativeAppInstalled = true;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            new FakeWebResourceRequest("https://drive.google.com/file/d/abc/view", false, true));
        Assert.assertTrue("Google web properties navigate by script after a tap and WebView reports no"
                + " gesture for that, so gating on one kept exactly the links the owner wants in his"
                + " applications inside the in-app browser, where he is not signed in",
            overridden);
        Assert.assertEquals(Collections.singletonList("https://drive.google.com/file/d/abc/view"),
            host.nativeAppUrls);
    }

    @Test
    public void aSubframeNavigationStaysInTheBrowser() {
        RecordingHost host = new RecordingHost();
        host.matchingNativeAppInstalled = true;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            new FakeWebResourceRequest("https://drive.google.com/file/d/abc/view", true, false));
        Assert.assertFalse("an embedded frame must not take over the whole screen", overridden);
        Assert.assertTrue(host.nativeAppUrls.isEmpty());
    }

    @Test
    @SuppressWarnings("deprecation")
    public void aNavigationWithoutGestureInformationStaysInTheBrowser() {
        RecordingHost host = new RecordingHost();
        host.matchingNativeAppInstalled = true;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean overridden = client.shouldOverrideUrlLoading(newWebView(),
            "https://drive.google.com/file/d/abc/view");
        Assert.assertFalse("a navigation that cannot be shown to be user initiated must stay in the browser",
            overridden);
        Assert.assertTrue(host.nativeAppUrls.isEmpty());
    }

    @Test
    public void aTappedLinkDoesNotPropagateHostException() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new ThrowingHost());
        Assert.assertFalse(client.shouldOverrideUrlLoading(newWebView(),
            tappedLink("https://drive.google.com/file/d/abc/view")));
    }

    @Test
    public void renderProcessGoneDelegatesToHostAndReturnsHostHandledTrue() {
        RecordingHost host = new RecordingHost();
        host.renderProcessGoneHandled = true;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        boolean handled = client.onRenderProcessGone(newWebView(), null);
        Assert.assertTrue(handled);
        Assert.assertTrue(host.events.contains("renderProcessGone:false"));
    }

    @Test
    public void renderProcessGoneReturnsTrueWhenHostRecoversEvenWithoutDetail() {
        RecordingHost host = new RecordingHost();
        host.renderProcessGoneHandled = true;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        Assert.assertTrue(client.onRenderProcessGone(newWebView(), null));
    }

    @Test
    public void projectBoardDesktopTabUsesDesktopViewport() {
        RecordingHost host = new RecordingHost();
        host.viewMode = BrowserViewMode.DESKTOP;
        host.injectMobileViewport = false;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        client.onPageStarted(webView, PROJECT_BOARD_URL, null);
        client.onPageCommitVisible(webView, PROJECT_BOARD_URL);
        client.onPageFinished(webView, PROJECT_BOARD_URL);
        Assert.assertTrue(webView.injectedDesktopViewport());
        Assert.assertFalse(webView.injectedMobileViewport());
    }

    @Test
    public void nonBoardDesktopTabStillUsesDesktopViewport() {
        RecordingHost host = new RecordingHost();
        host.viewMode = BrowserViewMode.DESKTOP;
        host.injectMobileViewport = false;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        client.onPageFinished(webView, "https://example.com/console");
        Assert.assertTrue(webView.injectedDesktopViewport());
        Assert.assertFalse(webView.injectedMobileViewport());
    }

    @Test
    public void consoleMobileTabUsesDeviceWidthMobileViewport() {
        RecordingHost host = new RecordingHost();
        host.viewMode = BrowserViewMode.MOBILE;
        host.injectMobileViewport = true;
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        client.onPageStarted(webView, "https://example.com/console", null);
        client.onPageCommitVisible(webView, "https://example.com/console");
        client.onPageFinished(webView, "https://example.com/console");
        Assert.assertTrue(webView.injectedMobileViewport());
        Assert.assertFalse(webView.injectedDesktopViewport());
    }

    @Test
    public void pageStartedDoesNotPropagateHostException() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new ThrowingHost());
        client.onPageStarted(newWebView(), "https://example.com/", null);
    }

    @Test
    public void pageCommitVisibleDoesNotPropagateHostException() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new ThrowingHost());
        client.onPageCommitVisible(newWebView(), "https://example.com/");
    }

    @Test
    public void pageFinishedDoesNotPropagateHostException() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new ThrowingHost());
        client.onPageFinished(newWebView(), "https://example.com/");
    }

    @Test
    public void visitedHistoryUpdateDoesNotPropagateHostException() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new ThrowingHost());
        client.doUpdateVisitedHistory(newWebView(), "https://example.com/page", true);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void mainFrameErrorDoesNotPropagateHostException() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new ThrowingHost());
        client.onReceivedError(newWebView(), -2, "net error", "https://example.com/");
    }

    @Test
    public void renderProcessGoneReturnsHandledTrueWhenHostThrows() {
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(new ThrowingHost());
        Assert.assertTrue(client.onRenderProcessGone(newWebView(), null));
    }

    @Test
    public void settingsLinkIsConsumedByBothUrlLoadingCallbacks() {
        String settingsUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";
        SettingsLinkRecordingHost requestHost = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient requestClient = new BrowserCoreWebViewClient(requestHost);
        Assert.assertTrue(requestClient.shouldOverrideUrlLoading(newWebView(), tappedLink(settingsUrl)));
        Assert.assertEquals(Collections.singletonList(SettingsLinkTarget.SETTINGS),
            requestHost.openedTargets);

        SettingsLinkRecordingHost stringHost = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient stringClient = new BrowserCoreWebViewClient(stringHost);
        Assert.assertTrue(stringClient.shouldOverrideUrlLoading(newWebView(), settingsUrl));
        Assert.assertEquals(Collections.singletonList(SettingsLinkTarget.SETTINGS),
            stringHost.openedTargets);
    }

    @Test
    public void ordinaryUrlIsNotConsumedByEitherUrlLoadingCallback() {
        String ordinaryUrl = "https://github.com/HiromiShikata/termux-app/releases";
        SettingsLinkRecordingHost requestHost = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient requestClient = new BrowserCoreWebViewClient(requestHost);
        Assert.assertFalse(requestClient.shouldOverrideUrlLoading(newWebView(), tappedLink(ordinaryUrl)));
        Assert.assertTrue(requestHost.openedTargets.isEmpty());

        SettingsLinkRecordingHost stringHost = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient stringClient = new BrowserCoreWebViewClient(stringHost);
        Assert.assertFalse(stringClient.shouldOverrideUrlLoading(newWebView(), ordinaryUrl));
        Assert.assertTrue(stringHost.openedTargets.isEmpty());
    }

    @Test
    public void settingsLinkHistoryUpdateGoesBackWithoutNotifyingHost() {
        String settingsUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        webView.canGoBackValue = true;
        client.doUpdateVisitedHistory(webView, settingsUrl, false);
        Assert.assertEquals(Collections.singletonList(SettingsLinkTarget.SETTINGS), host.openedTargets);
        Assert.assertEquals(1, webView.goBackCalls);
        Assert.assertTrue(host.browserHost.events.isEmpty());
    }

    @Test
    public void settingsLinkOverrideThenHistoryUpdateIsHandledOnceWithoutGoingBack() {
        String settingsUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        Assert.assertTrue(client.shouldOverrideUrlLoading(webView, tappedLink(settingsUrl)));
        client.doUpdateVisitedHistory(webView, settingsUrl, false);
        Assert.assertEquals(Collections.singletonList(SettingsLinkTarget.SETTINGS), host.openedTargets);
        Assert.assertEquals(0, webView.goBackCalls);
        Assert.assertTrue(host.browserHost.events.isEmpty());
    }

    @Test
    public void ordinaryUrlHistoryUpdateNotifiesHostWithoutGoingBack() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        client.doUpdateVisitedHistory(webView, "https://github.com/HiromiShikata/termux-app/releases", true);
        Assert.assertEquals(Collections.singletonList(
            "history:https://github.com/HiromiShikata/termux-app/releases:true"),
            host.browserHost.events);
        Assert.assertEquals(0, webView.goBackCalls);
    }

    @Test
    public void settingsLinkIsConsumedWithoutWebViewLoading() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        String settingsUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";
        Assert.assertTrue(client.shouldOverrideUrlLoading(webView, settingsUrl));
        Assert.assertEquals(Collections.singletonList(SettingsLinkTarget.SETTINGS), host.openedTargets);
        Assert.assertTrue(webView.loadedUrls.isEmpty());
        Assert.assertTrue(host.browserHost.externalBrowserUrls.isEmpty());
    }

    @Test
    public void httpSettingsLinksAreConsumedByBothNavigationCallbacksWithoutWebViewLoading() {
        String[] urls = new String[] {
            "http://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings",
            "HTTP://uminoseisaku.com/termux-app/open"
        };
        for (String url : urls) {
            SettingsLinkRecordingHost requestHost = new SettingsLinkRecordingHost();
            BrowserCoreWebViewClient requestClient = new BrowserCoreWebViewClient(requestHost);
            RecordingWebView requestWebView = newRecordingWebView();
            Assert.assertTrue(requestClient.shouldOverrideUrlLoading(requestWebView, tappedLink(url)));
            Assert.assertTrue(requestHost.openedTargets.isEmpty());
            Assert.assertEquals(Collections.singletonList("Settings link must use https"),
                requestHost.malformedReasons);
            Assert.assertTrue(requestWebView.loadedUrls.isEmpty());
            Assert.assertTrue(requestHost.browserHost.externalBrowserUrls.isEmpty());

            SettingsLinkRecordingHost stringHost = new SettingsLinkRecordingHost();
            BrowserCoreWebViewClient stringClient = new BrowserCoreWebViewClient(stringHost);
            RecordingWebView stringWebView = newRecordingWebView();
            Assert.assertTrue(stringClient.shouldOverrideUrlLoading(stringWebView, url));
            Assert.assertTrue(stringHost.openedTargets.isEmpty());
            Assert.assertEquals(Collections.singletonList("Settings link must use https"),
                stringHost.malformedReasons);
            Assert.assertTrue(stringWebView.loadedUrls.isEmpty());
            Assert.assertTrue(stringHost.browserHost.externalBrowserUrls.isEmpty());
        }
    }

    @Test
    public void settingsLinkPageCallbacksDoNotReachHost() {
        String settingsUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open="
                + "session-definition-config&url=https%3A%2F%2Fexample.com%2Fx";
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();

        client.onPageStarted(webView, settingsUrl, null);
        client.onPageCommitVisible(webView, settingsUrl);
        client.onPageFinished(webView, settingsUrl);

        Assert.assertTrue(host.browserHost.events.isEmpty());
    }

    @Test
    public void handledSettingsLinkHistoryGoesBackWhenWebViewCanGoBack() {
        String settingsUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open="
                + "session-definition-config&url=https%3A%2F%2Fexample.com%2Fx";
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        webView.canGoBackValue = true;

        client.doUpdateVisitedHistory(webView, settingsUrl, false);

        Assert.assertEquals(1, webView.goBackCalls);
        Assert.assertTrue(webView.loadedUrls.isEmpty());
        Assert.assertTrue(host.browserHost.events.isEmpty());
    }

    @Test
    public void handledSettingsLinkHistoryDoesNothingWhenWebViewCannotGoBack() {
        String settingsUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open="
                + "session-definition-config&url=https%3A%2F%2Fexample.com%2Fx";
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();

        client.doUpdateVisitedHistory(webView, settingsUrl, false);

        Assert.assertEquals(0, webView.goBackCalls);
        Assert.assertTrue(webView.loadedUrls.isEmpty());
        Assert.assertEquals(0, webView.clearHistoryCalls);
        Assert.assertTrue(host.browserHost.events.isEmpty());
    }

    @Test
    public void ordinaryGithubHistoryUpdateReachesHostWithoutNavigationChange() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        String ordinaryUrl = "https://github.com/HiromiShikata/termux-app/releases";

        client.doUpdateVisitedHistory(webView, ordinaryUrl, true);

        Assert.assertEquals(Collections.singletonList("history:" + ordinaryUrl + ":true"),
            host.browserHost.events);
        Assert.assertEquals(0, webView.goBackCalls);
        Assert.assertTrue(webView.loadedUrls.isEmpty());
    }

    @Test
    public void malformedSettingsLinkIsConsumedWithoutHostPageCallbacks() {
        String malformedUrl =
            "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open="
                + "session-definition-config&url=https%3A%2F%2Fexample.com%2Fa b";
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);

        Assert.assertTrue(client.shouldOverrideUrlLoading(newWebView(), malformedUrl));
        Assert.assertTrue(host.browserHost.events.isEmpty());
    }

    @Test
    public void settingsHistoryWithBackStackGoesBackWithoutLoadingOrNotifyingHost() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        webView.canGoBackValue = true;

        client.doUpdateVisitedHistory(webView, SettingsLinkReleasePage.URL
            + "#hs-termux-open=settings", false);

        Assert.assertEquals(1, webView.goBackCalls);
        Assert.assertTrue(webView.loadedUrls.isEmpty());
        Assert.assertTrue(host.browserHost.events.isEmpty());
    }

    @Test
    public void settingsHistoryWithoutBackStackDoesNotLoadOrClearHistory() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        String settingsUrl = SettingsLinkReleasePage.URL + "#hs-termux-open=settings";

        client.doUpdateVisitedHistory(webView, settingsUrl, false);

        Assert.assertTrue(webView.loadedUrls.isEmpty());
        Assert.assertEquals(0, webView.goBackCalls);
        Assert.assertEquals(0, webView.clearHistoryCalls);
        client.onPageFinished(webView, SettingsLinkReleasePage.URL);
        client.onPageFinished(webView, SettingsLinkReleasePage.URL);
        Assert.assertEquals(0, webView.clearHistoryCalls);
    }

    @Test
    public void pageFinishedNeverClearsHistoryForAnyUrl() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();

        client.onPageFinished(webView, "https://example.com/");
        client.onPageFinished(webView, SettingsLinkReleasePage.URL
            + "#hs-termux-open=settings");

        Assert.assertEquals(0, webView.clearHistoryCalls);
    }

    @Test
    public void handledThenDuplicateSettingsHistoryDoesNothing() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        webView.canGoBackValue = true;
        String settingsUrl = SettingsLinkReleasePage.URL + "#hs-termux-open=settings";

        client.doUpdateVisitedHistory(webView, settingsUrl, false);
        client.doUpdateVisitedHistory(webView, settingsUrl, false);

        Assert.assertEquals(1, webView.goBackCalls);
        Assert.assertTrue(webView.loadedUrls.isEmpty());
        Assert.assertTrue(host.browserHost.events.isEmpty());
        Assert.assertEquals(1, host.openedTargets.size());
    }

    @Test
    public void pageStartedNotifiesHostForOrdinaryUrlButNotSettingsLink() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();

        client.onPageStarted(webView, "https://example.com/", null);
        client.onPageStarted(webView, SettingsLinkReleasePage.URL + "#hs-termux-open=settings", null);

        Assert.assertTrue(host.browserHost.events.contains("started:https://example.com/"));
        Assert.assertFalse(host.browserHost.events.contains("started:" + SettingsLinkReleasePage.URL
            + "#hs-termux-open=settings"));
    }

    @Test
    public void ordinaryPageStartClearsPendingHistoryDuplicate() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        String settingsUrl = SettingsLinkReleasePage.URL + "#hs-termux-open=settings";

        client.doUpdateVisitedHistory(webView, settingsUrl, false);
        client.onPageStarted(webView, "https://example.com/", null);
        client.doUpdateVisitedHistory(webView, settingsUrl, false);

        Assert.assertEquals(2, host.openedTargets.size());
    }

    @Test
    public void duplicateSettingsHistoryCallbackDoesNotPerformAnotherWebViewAction() {
        SettingsLinkRecordingHost host = new SettingsLinkRecordingHost();
        BrowserCoreWebViewClient client = new BrowserCoreWebViewClient(host);
        RecordingWebView webView = newRecordingWebView();
        webView.canGoBackValue = true;
        String settingsUrl = SettingsLinkReleasePage.URL + "#hs-termux-open=settings";

        client.doUpdateVisitedHistory(webView, settingsUrl, false);
        client.doUpdateVisitedHistory(webView, settingsUrl, false);

        Assert.assertEquals(1, webView.goBackCalls);
        Assert.assertTrue(webView.loadedUrls.isEmpty());
        Assert.assertTrue(host.browserHost.events.isEmpty());
        Assert.assertEquals(1, host.openedTargets.size());
    }

}
