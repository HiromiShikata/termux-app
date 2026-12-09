package com.termux.app.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.termux.app.settingslink.SettingsLinkParser;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class BrowserSettingsLinkInterceptScriptInstrumentedTest {

    private static final long CALLBACK_TIMEOUT_SECONDS = 15L;

    private static final long TEARDOWN_SETTLE_MILLIS = 2000L;

    private static final int WEB_VIEW_PHYSICAL_WIDTH_PX = 1080;

    private static final int WEB_VIEW_PHYSICAL_HEIGHT_PX = 1920;

    private static final String BASE_URL = "https://github.com/HiromiShikata/termux-app";

    private static final String SETTINGS_URL =
        "https://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";

    private static final String PLAIN_URL = "https://github.com/HiromiShikata/termux-app/issues";

    private static final String HTTP_UMINOSEISAKU_URL =
        "http://uminoseisaku.com/termux-app/open#hs-termux-open=settings";

    private static final String TRAILING_SLASH_UMINOSEISAKU_URL =
        "https://uminoseisaku.com/termux-app/open/#hs-termux-open=settings";

    private static final String UPPERCASE_GITHUB_URL =
        "HTTPS://github.com/HiromiShikata/termux-app/releases/latest#hs-termux-open=settings";

    private static final String LOOKALIKE_URL =
        "https://uminoseisaku.com.evil.example/termux-app/open#hs-termux-open=settings";

    private static final String PAGE_HTML = "<!DOCTYPE html><html><body>"
        + "<a id=\"settings\" href=\"" + SETTINGS_URL + "\">settings</a>"
        + "<a id=\"httpSettings\" href=\"" + HTTP_UMINOSEISAKU_URL + "\">http settings</a>"
        + "<a id=\"uppercaseSettings\" href=\"" + UPPERCASE_GITHUB_URL + "\">uppercase settings</a>"
        + "<a id=\"trailingSlashSettings\" href=\"" + TRAILING_SLASH_UMINOSEISAKU_URL + "\">trailing slash settings</a>"
        + "<a id=\"lookalike\" href=\"" + LOOKALIKE_URL + "\">lookalike</a>"
        + "<a id=\"plain\" href=\"" + PLAIN_URL + "\">plain</a>"
        + "<script>window.__pageHandled=[];document.addEventListener('click',function(event){"
        + "var anchor=event.target.closest('a[href]');if(anchor){event.preventDefault();"
        + "window.__pageHandled.push(anchor.id);history.pushState(null,'',anchor.href);}},false);"
        + "</script></body></html>";

    @Test
    public void settingsLinkIsInterceptedBeforeThePageHandler() throws InterruptedException {
        CountDownLatch pageLatch = new CountDownLatch(1);
        CountDownLatch settingsOverrideLatch = new CountDownLatch(1);
        List<String> overrideUrls = new CopyOnWriteArrayList<>();
        AtomicReference<WebView> webViewRef = new AtomicReference<>();
        boolean documentStartSupported =
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);

        runOnMainSync(() -> {
            WebView webView = createWebView(pageLatch, settingsOverrideLatch, overrideUrls,
                null, documentStartSupported);
            if (documentStartSupported) {
                WebViewCompat.addDocumentStartJavaScript(webView, BrowserSettingsLinkInterceptScript.source(),
                    BrowserViewportInjector.ALLOWED_ORIGIN_RULES);
            }
            webViewRef.set(webView);
            webView.loadDataWithBaseURL(BASE_URL, PAGE_HTML, "text/html", "utf-8", null);
        });

        assertTrue("page did not finish loading within timeout",
            pageLatch.await(CALLBACK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        runOnMainSync(() -> webViewRef.get().evaluateJavascript(
            "document.getElementById('settings').click()", null));
        assertTrue("settings link did not reach shouldOverrideUrlLoading within timeout",
            settingsOverrideLatch.await(CALLBACK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals(java.util.Collections.singletonList(SETTINGS_URL), overrideUrls);
        assertEquals("\"[]\"", evaluateJavascript(webViewRef.get(),
            "JSON.stringify(window.__pageHandled)"));
        assertEquals("\"" + BASE_URL + "\"", evaluateJavascript(webViewRef.get(), "location.href"));

        runOnMainSync(() -> webViewRef.get().destroy());
    }

    @Test
    public void schemeIndependentSettingsAnchorsAreInterceptedAndLookAlikeIsNot() throws InterruptedException {
        CountDownLatch pageLatch = new CountDownLatch(1);
        List<String> overrideUrls = new CopyOnWriteArrayList<>();
        BlockingQueue<String> settingsOverrideUrls = new LinkedBlockingQueue<>();
        AtomicReference<WebView> webViewRef = new AtomicReference<>();
        boolean documentStartSupported =
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);

        try {
            runOnMainSync(() -> {
                WebView webView = createWebView(pageLatch, null, overrideUrls, settingsOverrideUrls,
                    documentStartSupported);
                if (documentStartSupported) {
                    WebViewCompat.addDocumentStartJavaScript(webView, BrowserSettingsLinkInterceptScript.source(),
                        BrowserViewportInjector.ALLOWED_ORIGIN_RULES);
                }
                webViewRef.set(webView);
                webView.loadDataWithBaseURL(BASE_URL, PAGE_HTML, "text/html", "utf-8", null);
            });

            assertTrue("page did not finish loading within timeout",
                pageLatch.await(CALLBACK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            String[][] anchors = {
                {"httpSettings", HTTP_UMINOSEISAKU_URL},
                {"uppercaseSettings", UPPERCASE_GITHUB_URL},
                {"trailingSlashSettings", TRAILING_SLASH_UMINOSEISAKU_URL},
                {"lookalike", null}
            };
            for (String[] anchor : anchors) {
                runOnMainSync(() -> webViewRef.get().evaluateJavascript(
                    "document.getElementById('" + anchor[0] + "').click()", null));
                String overrideUrl = settingsOverrideUrls.poll(CALLBACK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (anchor[1] == null) {
                    assertEquals(null, overrideUrl);
                    assertEquals("\"true\"", evaluateJavascript(webViewRef.get(),
                        "String(window.__pageHandled.includes('" + anchor[0] + "'))"));
                } else {
                    assertSettingsUrlEquals(anchor[1], overrideUrl);
                }
            }
        } finally {
            runOnMainSync(() -> {
                if (webViewRef.get() != null) {
                    webViewRef.get().stopLoading();
                    webViewRef.get().destroy();
                }
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(TEARDOWN_SETTLE_MILLIS);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        }
    }

    @Test
    public void nonSettingsAnchorIsHandledByThePage() throws InterruptedException {
        CountDownLatch pageLatch = new CountDownLatch(1);
        CountDownLatch settingsOverrideLatch = new CountDownLatch(1);
        List<String> overrideUrls = new CopyOnWriteArrayList<>();
        AtomicReference<WebView> webViewRef = new AtomicReference<>();
        boolean documentStartSupported =
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);

        try {
            runOnMainSync(() -> {
                WebView webView = createWebView(pageLatch, settingsOverrideLatch, overrideUrls,
                    null, documentStartSupported);
                if (documentStartSupported) {
                    WebViewCompat.addDocumentStartJavaScript(webView, BrowserSettingsLinkInterceptScript.source(),
                        BrowserViewportInjector.ALLOWED_ORIGIN_RULES);
                }
                webViewRef.set(webView);
                webView.loadDataWithBaseURL(BASE_URL, PAGE_HTML, "text/html", "utf-8", null);
            });

            assertTrue("page did not finish loading within timeout",
                pageLatch.await(CALLBACK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            runOnMainSync(() -> webViewRef.get().evaluateJavascript(
                "document.getElementById('plain').click()", null));
            assertEquals("\"[\\\"plain\\\"]\"", evaluateJavascript(webViewRef.get(),
                "JSON.stringify(window.__pageHandled)"));
            assertTrue(!overrideUrls.contains(PLAIN_URL));
        } finally {
            runOnMainSync(() -> {
                if (webViewRef.get() != null) {
                    webViewRef.get().stopLoading();
                    webViewRef.get().destroy();
                }
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(TEARDOWN_SETTLE_MILLIS);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        }
    }

    private static WebView createWebView(CountDownLatch pageLatch, CountDownLatch settingsOverrideLatch,
                                         List<String> overrideUrls, BlockingQueue<String> settingsOverrideUrls,
                                         boolean documentStartSupported) {
        WebView webView = new WebView(targetContext());
        webView.getSettings().setJavaScriptEnabled(true);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                if (documentStartSupported) {
                    pageLatch.countDown();
                } else {
                    view.evaluateJavascript(BrowserSettingsLinkInterceptScript.source(),
                        value -> pageLatch.countDown());
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return recordOverride(request.getUrl().toString(), overrideUrls, settingsOverrideLatch,
                    settingsOverrideUrls);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return recordOverride(url, overrideUrls, settingsOverrideLatch, settingsOverrideUrls);
            }
        });
        layoutOffscreen(webView);
        return webView;
    }

    private static boolean recordOverride(String url, List<String> overrideUrls,
                                          CountDownLatch settingsOverrideLatch,
                                          BlockingQueue<String> settingsOverrideUrls) {
        overrideUrls.add(url);
        if (SettingsLinkParser.isSettingsLinkUrl(url)) {
            if (settingsOverrideLatch != null) settingsOverrideLatch.countDown();
            if (settingsOverrideUrls != null) settingsOverrideUrls.offer(url);
        }
        return true;
    }

    private static void assertSettingsUrlEquals(String expected, String actual) {
        assertTrue(actual != null);
        android.net.Uri expectedUri = android.net.Uri.parse(expected);
        android.net.Uri actualUri = android.net.Uri.parse(actual);
        assertTrue(expectedUri.getScheme().equalsIgnoreCase(actualUri.getScheme()));
        assertTrue(expectedUri.getHost().equalsIgnoreCase(actualUri.getHost()));
        assertEquals(expectedUri.getPath(), actualUri.getPath());
        assertEquals(expectedUri.getFragment(), actualUri.getFragment());
    }

    private static String evaluateJavascript(WebView webView, String script) throws InterruptedException {
        AtomicReference<String> valueRef = new AtomicReference<>();
        CountDownLatch valueLatch = new CountDownLatch(1);
        runOnMainSync(() -> webView.evaluateJavascript(script, value -> {
            valueRef.set(value);
            valueLatch.countDown();
        }));
        assertTrue("evaluateJavascript did not return within timeout",
            valueLatch.await(CALLBACK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return valueRef.get();
    }

    private static void layoutOffscreen(WebView webView) {
        webView.setLayoutParams(new ViewGroup.LayoutParams(
            WEB_VIEW_PHYSICAL_WIDTH_PX, WEB_VIEW_PHYSICAL_HEIGHT_PX));
        webView.measure(
            View.MeasureSpec.makeMeasureSpec(WEB_VIEW_PHYSICAL_WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(WEB_VIEW_PHYSICAL_HEIGHT_PX, View.MeasureSpec.EXACTLY));
        webView.layout(0, 0, WEB_VIEW_PHYSICAL_WIDTH_PX, WEB_VIEW_PHYSICAL_HEIGHT_PX);
    }

    private static void runOnMainSync(Runnable runnable) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(runnable);
    }

    private static Context targetContext() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }
}
