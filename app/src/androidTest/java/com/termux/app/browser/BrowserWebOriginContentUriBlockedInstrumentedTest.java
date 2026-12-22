package com.termux.app.browser;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import android.util.Base64;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.core.content.FileProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The in-app browser enables WebView content access so the file chooser's content:// results are
 * readable. These tests pin down that a page served from an http(s) origin still cannot load
 * content:// URIs, and prove the detector can fail: a page whose own origin is content:// does load
 * the same URI, so an empty leak list for the https origin is a real negative result.
 */
@RunWith(AndroidJUnit4.class)
public class BrowserWebOriginContentUriBlockedInstrumentedTest {

    private static final String PNG_BASE64 =
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==";

    private static final String HTTPS_PAGE_URL = "https://web-origin.example/probe.html";

    private static final long PAGE_TIMEOUT_MILLIS = 30_000L;

    private static final long POLL_MILLIS = 250L;

    @Test
    public void httpsPageCannotLoadContentUriWhileContentPageCan() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File directory = new File(context.getCacheDir(), "apkupdate");
        Assert.assertTrue(directory.isDirectory() || directory.mkdirs());
        File imageFile = new File(directory, "web-origin-content-uri-probe.png");
        File pageFile = new File(directory, "web-origin-content-uri-probe.html");
        byte[] png = Base64.decode(PNG_BASE64, Base64.DEFAULT);
        try (FileOutputStream stream = new FileOutputStream(imageFile)) {
            stream.write(png);
        }
        String authority = context.getPackageName() + ".apkupdate.fileprovider";
        Uri imageUri = FileProvider.getUriForFile(context, authority, imageFile);
        String html = probePage(imageUri.toString());
        try (FileOutputStream stream = new FileOutputStream(pageFile)) {
            stream.write(html.getBytes(StandardCharsets.UTF_8));
        }
        try {
            Assert.assertEquals("the provider must serve the file to the app itself",
                png.length, readViaContentResolver(context, imageUri).length);

            Uri pageUri = FileProvider.getUriForFile(context, authority, pageFile);
            String contentPageLeaks = leaksSeenByPage(context, pageUri.toString(), null);
            Assert.assertTrue("detector sensitivity: a page loaded from a content URI must be seen loading the image, got "
                + contentPageLeaks, contentPageLeaks.contains("img"));

            String httpsPageLeaks = leaksSeenByPage(context, HTTPS_PAGE_URL, html);
            Assert.assertEquals("a page loaded from an https origin must not load the content URI by any vector",
                "[]", httpsPageLeaks);
        } finally {
            Assert.assertTrue(imageFile.delete());
            Assert.assertTrue(pageFile.delete());
        }
    }

    private static String probePage(String uri) {
        return "<!doctype html><html><body><script>"
            + "window.__done=false;window.__leaks=[];var u='" + uri + "';"
            + "fetch(u).then(function(r){return r.blob()}).then(function(b){if(b.size>0)window.__leaks.push('fetch')}).catch(function(){});"
            + "var x=new XMLHttpRequest();x.onload=function(){if(x.status===200||x.status===0)window.__leaks.push('xhr')};"
            + "try{x.open('GET',u);x.send();}catch(e){}"
            + "var f=document.createElement('iframe');f.onload=function(){try{if(f.contentDocument&&f.contentDocument.body&&f.contentDocument.body.children.length>0)window.__leaks.push('iframe')}catch(e){}};f.src=u;document.body.appendChild(f);"
            + "var i=new Image();i.onload=function(){window.__leaks.push('img')};i.src=u;"
            + "setTimeout(function(){window.__done=true;},4000);"
            + "</script></body></html>";
    }

    private static String leaksSeenByPage(Context context, String pageUrl, String interceptedHtml) throws Exception {
        WebView webView = createConfiguredWebView(context);
        if (interceptedHtml != null) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> webView.setWebViewClient(new WebViewClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                    if (!pageUrl.equals(request.getUrl().toString())) {
                        return null;
                    }
                    return new WebResourceResponse("text/html", "UTF-8",
                        new ByteArrayInputStream(interceptedHtml.getBytes(StandardCharsets.UTF_8)));
                }
            }));
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> webView.loadUrl(pageUrl));
        Assert.assertEquals("the page must finish its attempts for " + pageUrl,
            "true", waitForTrue(webView, "window.__done"));
        String leaks = evaluate(webView, "JSON.stringify(window.__leaks)");
        InstrumentationRegistry.getInstrumentation().runOnMainSync(webView::destroy);
        return leaks;
    }

    private static WebView createConfiguredWebView(Context context) {
        AtomicReference<WebView> holder = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            WebView webView = new WebView(context);
            BrowserWebViewConfigurator.apply(webView, BrowserViewMode.MOBILE, null);
            holder.set(webView);
        });
        return holder.get();
    }

    private static byte[] readViaContentResolver(Context context, Uri uri) throws Exception {
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            Assert.assertNotNull(stream);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[1024];
            int read;
            while ((read = stream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toByteArray();
        }
    }

    private static String waitForTrue(WebView webView, String expression) throws Exception {
        long deadline = SystemClock.uptimeMillis() + PAGE_TIMEOUT_MILLIS;
        String value = "null";
        while (SystemClock.uptimeMillis() < deadline) {
            value = evaluate(webView, expression);
            if ("true".equals(value)) {
                return value;
            }
            SystemClock.sleep(POLL_MILLIS);
        }
        return value;
    }

    private static String evaluate(WebView webView, String expression) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>("null");
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
            () -> webView.evaluateJavascript(expression, value -> {
                result.set(value);
                latch.countDown();
            }));
        Assert.assertTrue("script evaluation must return", latch.await(10, TimeUnit.SECONDS));
        String raw = result.get();
        if (raw != null && raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            return raw.substring(1, raw.length() - 1).replace("\\\"", "\"");
        }
        return raw;
    }
}
