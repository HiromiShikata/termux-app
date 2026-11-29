package com.termux.app.browser;

import android.graphics.Bitmap;
import android.os.Build;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.termux.app.settingslink.SettingsLinkRouter;
import com.termux.app.settingslink.SettingsLinkParser;
import com.termux.app.settingslink.SettingsLinkReleasePage;

public final class BrowserCoreWebViewClient extends BrowserHttpAuthWebViewClient {

    public interface Host {

        @NonNull
        BrowserViewMode getViewMode();

        boolean shouldInjectMobileViewport();

        @Nullable
        default String getDocumentStartViewportScript() {
            return null;
        }

        void onPageStarted(@NonNull WebView view, @Nullable String url);

        void onPageCommitVisible(@NonNull WebView view, @Nullable String url);

        boolean onPageFinished(@NonNull WebView view, @Nullable String url);

        void onVisitedHistoryUpdated(@NonNull WebView view, @Nullable String url, boolean isReload);

        void onMainFrameError(@NonNull WebView view);

        boolean onRenderProcessGone(@NonNull WebView view, boolean didCrash);

        void openInExternalBrowser(@NonNull String url);

        boolean openInMatchingNativeApp(@NonNull String url);

        default SettingsLinkRouter getSettingsLinkRouter() {
            return null;
        }
    }

    private final Host mHost;

    private final BrowserWebViewCallbackGuard mCallbackGuard;

    private final BrowserSettingsLinkNavigation mSettingsLinkNavigation;

    private boolean mCleanupPending;

    public BrowserCoreWebViewClient(@NonNull Host host) {
        this(host, new BrowserWebViewCallbackGuard("BrowserCoreWebViewClient"));
    }

    BrowserCoreWebViewClient(@NonNull Host host, @NonNull BrowserWebViewCallbackGuard callbackGuard) {
        this.mHost = host;
        this.mCallbackGuard = callbackGuard;
        SettingsLinkRouter router = host.getSettingsLinkRouter();
        this.mSettingsLinkNavigation = router == null ? null : new BrowserSettingsLinkNavigation(router);
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        return mCallbackGuard.runReturning("shouldOverrideUrlLoading", false, () -> {
            String url = request == null || request.getUrl() == null ? null : request.getUrl().toString();
            if (mSettingsLinkNavigation != null && mSettingsLinkNavigation.consumeOverrideUrlLoading(url)) return true;
            if (routeToExternalBrowserIfRequired(url)) return true;
            return routeToMatchingNativeAppIfRequired(url, request);
        });
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean shouldOverrideUrlLoading(WebView view, String url) {
        return mCallbackGuard.runReturning("shouldOverrideUrlLoading", false,
            () -> {
                if (mSettingsLinkNavigation != null && mSettingsLinkNavigation.consumeOverrideUrlLoading(url)) return true;
                return routeToExternalBrowserIfRequired(url);
            });
    }

    private boolean routeToExternalBrowserIfRequired(@Nullable String url) {
        if (url == null || !BrowserGoogleSignInRedirect.requiresExternalBrowser(url)) return false;
        mHost.openInExternalBrowser(url);
        return true;
    }

    private boolean routeToMatchingNativeAppIfRequired(@Nullable String url,
                                                       @Nullable WebResourceRequest request) {
        if (url == null || request == null) return false;
        if (!request.isForMainFrame()) return false;
        return mHost.openInMatchingNativeApp(url);
    }

    @Override
    public void onPageStarted(WebView view, String url, Bitmap favicon) {
        super.onPageStarted(view, url, favicon);
        mCallbackGuard.run("onPageStarted", () -> {
            if (mSettingsLinkNavigation != null) mSettingsLinkNavigation.onNavigationStarted();
            if (SettingsLinkParser.isSettingsLinkUrl(url)) return;
            mHost.onPageStarted(view, url);
            injectViewport(view, url);
        });
    }

    @Override
    public void onPageCommitVisible(WebView view, String url) {
        super.onPageCommitVisible(view, url);
        mCallbackGuard.run("onPageCommitVisible", () -> {
            if (SettingsLinkParser.isSettingsLinkUrl(url)) return;
            if (mSettingsLinkNavigation != null) mSettingsLinkNavigation.onNavigationStarted();
            mHost.onPageCommitVisible(view, url);
            injectViewport(view, url);
        });
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);
        mCallbackGuard.run("onPageFinished", () -> {
            if (SettingsLinkParser.isSettingsLinkUrl(url)) return;
            if (mCleanupPending) {
                view.clearHistory();
                mCleanupPending = false;
            }
            boolean dismissed = mHost.onPageFinished(view, url);
            if (dismissed) return;
            injectViewport(view, url);
        });
    }

    @Override
    public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
        super.doUpdateVisitedHistory(view, url, isReload);
        mCallbackGuard.run("doUpdateVisitedHistory",
            () -> {
                if (SettingsLinkParser.isSettingsLinkUrl(url)) {
                    if (mSettingsLinkNavigation == null) return;
                    BrowserVisitedHistoryDecision decision =
                        mSettingsLinkNavigation.consumeVisitedHistoryUpdate(url);
                    if (decision == BrowserVisitedHistoryDecision.HANDLED_SETTINGS_LINK) {
                        mCleanupPending = true;
                        if (view.canGoBack()) view.goBack();
                        else view.loadUrl(SettingsLinkReleasePage.URL);
                        return;
                    }
                    if (decision == BrowserVisitedHistoryDecision.DUPLICATE_SETTINGS_LINK) return;
                    return;
                }
                mHost.onVisitedHistoryUpdated(view, url, isReload);
            });
    }

    @Override
    public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
        super.onReceivedError(view, request, error);
        mCallbackGuard.run("onReceivedError", () -> {
            if (!request.isForMainFrame()) return;
            mHost.onMainFrameError(view);
        });
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
        super.onReceivedError(view, errorCode, description, failingUrl);
        mCallbackGuard.run("onReceivedError", () -> mHost.onMainFrameError(view));
    }

    @Override
    @RequiresApi(Build.VERSION_CODES.O)
    public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
        return mCallbackGuard.runReturning("onRenderProcessGone", true, () -> {
            boolean didCrash = detail != null && detail.didCrash();
            boolean handled = mHost.onRenderProcessGone(view, didCrash);
            return handled || super.onRenderProcessGone(view, detail);
        });
    }

    private void injectViewport(@NonNull WebView view, @Nullable String url) {
        String documentStartScript = mHost.getDocumentStartViewportScript();
        if (mHost.getViewMode().isDesktop()) {
            if (BrowserDesktopViewport.INJECTION_SCRIPT.equals(documentStartScript)) return;
            view.evaluateJavascript(BrowserDesktopViewport.INJECTION_SCRIPT, null);
        } else if (mHost.shouldInjectMobileViewport()) {
            if (BrowserMobileViewport.INJECTION_SCRIPT.equals(documentStartScript)) return;
            view.evaluateJavascript(BrowserMobileViewport.INJECTION_SCRIPT, null);
        }
    }
}
