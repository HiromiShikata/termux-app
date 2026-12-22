package com.termux.app.browser;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import android.webkit.WebView;

import androidx.core.content.FileProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;


import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class BrowserWebOriginContentUriBlockedInstrumentedTest {

    private static final String SECRET = "content-uri-secret-for-web-origin-test";

    private static final long PAGE_TIMEOUT_MILLIS = 30_000L;

    private static final long POLL_MILLIS = 250L;

    @Test
    public void webPageOnHttpsOriginCannotReadContentUrisEvenThoughContentAccessIsEnabled() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File secretDirectory = new File(context.getCacheDir(), "apkupdate");
        Assert.assertTrue(secretDirectory.isDirectory() || secretDirectory.mkdirs());
        File secretFile = new File(secretDirectory, "web-origin-content-uri-secret.txt");
        try (FileOutputStream stream = new FileOutputStream(secretFile)) {
            stream.write(SECRET.getBytes(StandardCharsets.UTF_8));
        }
        try {
            Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".apkupdate.fileprovider", secretFile);
            Assert.assertEquals("the provider must serve the file to the app itself, otherwise this test proves nothing",
                SECRET, readViaContentResolver(context, uri));

            WebView webView = createConfiguredWebView(context);
            String html = "<!doctype html><html><body><script>"
                + "window.__done=false;window.__leaks=[];"
                + "var u='" + uri + "';"
                + "var s='" + SECRET + "';"
                + "fetch(u).then(function(r){return r.text()}).then(function(t){if(t.indexOf(s)>=0)window.__leaks.push('fetch')})"
                + ".catch(function(){});"
                + "var x=new XMLHttpRequest();x.onload=function(){if(x.responseText.indexOf(s)>=0)window.__leaks.push('xhr')};"
                + "try{x.open('GET',u);x.send();}catch(e){}"
                + "var f=document.createElement('iframe');f.src=u;document.body.appendChild(f);"
                + "var i=new Image();i.onload=function(){window.__leaks.push('img')};i.src=u;"
                + "setTimeout(function(){"
                + "try{if(f.contentDocument&&f.contentDocument.body&&f.contentDocument.body.innerText.indexOf(s)>=0)window.__leaks.push('iframe')}catch(e){}"
                + "window.__done=true;},4000);"
                + "</script></body></html>";
            InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> webView.loadDataWithBaseURL("https://web-origin.example/", html, "text/html", "UTF-8", null));

            Assert.assertEquals("the page must finish its attempts", "true", waitForScriptValue(webView, "window.__done"));
            Assert.assertEquals("no content:// vector may deliver the file to a web page", "[]",
                evaluate(webView, "JSON.stringify(window.__leaks)"));
        } finally {
            Assert.assertTrue(secretFile.delete());
        }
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

    private static String readViaContentResolver(Context context, Uri uri) throws Exception {
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            Assert.assertNotNull(stream);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String waitForScriptValue(WebView webView, String expression) throws Exception {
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
