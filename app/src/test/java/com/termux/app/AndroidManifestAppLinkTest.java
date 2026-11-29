package com.termux.app;

import org.junit.Assert;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

public class AndroidManifestAppLinkTest {

    private static final String ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android";
    private static final String TERMUX_ACTIVITY = "com.termux.app.TermuxActivity";
    private static final String UMINOSEISAKU_HOST = "uminoseisaku.com";

    @Test
    public void manifestDefinesOnlyTheCanonicalVerifiedAppLink() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document manifest = factory.newDocumentBuilder().parse(
            new File("src/main/AndroidManifest.xml"));
        Element termuxActivity = findActivity(manifest, TERMUX_ACTIVITY);
        Assert.assertNotNull(termuxActivity);

        NodeList filters = termuxActivity.getElementsByTagName("intent-filter");
        int verifiedFilterCount = 0;
        Element verifiedFilter = null;
        for (int index = 0; index < filters.getLength(); index++) {
            Element filter = (Element) filters.item(index);
            if ("true".equals(filter.getAttributeNS(ANDROID_NAMESPACE, "autoVerify"))) {
                verifiedFilterCount++;
                verifiedFilter = filter;
            }
        }
        Assert.assertEquals(1, verifiedFilterCount);
        Assert.assertNotNull(verifiedFilter);
        assertContainsChildAttribute(verifiedFilter, "action", "name", "android.intent.action.VIEW");
        assertContainsChildAttribute(verifiedFilter, "category", "name", "android.intent.category.DEFAULT");
        assertContainsChildAttribute(verifiedFilter, "category", "name", "android.intent.category.BROWSABLE");

        Set<String> hosts = new HashSet<>();
        Set<String> paths = new HashSet<>();
        NodeList dataElements = verifiedFilter.getElementsByTagName("data");
        Assert.assertEquals(2, dataElements.getLength());
        for (int index = 0; index < dataElements.getLength(); index++) {
            Element data = (Element) dataElements.item(index);
            String host = data.getAttributeNS(ANDROID_NAMESPACE, "host");
            hosts.add(host);
            Assert.assertEquals("https", data.getAttributeNS(ANDROID_NAMESPACE, "scheme"));
            Assert.assertEquals(UMINOSEISAKU_HOST, host);
            Assert.assertFalse(data.hasAttributeNS(ANDROID_NAMESPACE, "pathPrefix"));
            Assert.assertFalse(data.hasAttributeNS(ANDROID_NAMESPACE, "pathPattern"));
            paths.add(data.getAttributeNS(ANDROID_NAMESPACE, "path"));
        }
        Assert.assertEquals(1, hosts.size());
        Assert.assertTrue(hosts.contains(UMINOSEISAKU_HOST));
        Assert.assertEquals(2, paths.size());
        Assert.assertTrue(paths.contains("/termux-app/open"));
        Assert.assertTrue(paths.contains("/termux-app/open/"));

        Element meetFilter = null;
        for (int index = 0; index < filters.getLength(); index++) {
            Element filter = (Element) filters.item(index);
            if (filter == verifiedFilter) continue;
            Assert.assertFalse(hasHost(filter, UMINOSEISAKU_HOST));
            if (hasAction(filter, "android.intent.action.VIEW")) {
                if (hasHost(filter, "meet.google.com")) meetFilter = filter;
            }
        }
        Assert.assertNotNull(meetFilter);
        Assert.assertNotSame(verifiedFilter, meetFilter);
        Assert.assertFalse(hasHost(meetFilter, UMINOSEISAKU_HOST));

        NodeList allElements = manifest.getElementsByTagName("intent-filter");
        for (int index = 0; index < allElements.getLength(); index++) {
            Element filter = (Element) allElements.item(index);
            Assert.assertTrue(filter == verifiedFilter || !hasHost(filter, UMINOSEISAKU_HOST));
        }
    }

    private static Element findActivity(Document manifest, String expectedName) {
        NodeList activities = manifest.getElementsByTagName("activity");
        for (int index = 0; index < activities.getLength(); index++) {
            Element activity = (Element) activities.item(index);
            String name = activity.getAttributeNS(ANDROID_NAMESPACE, "name");
            if (expectedName.equals(name) || ".app.TermuxActivity".equals(name)) return activity;
        }
        return null;
    }

    private static void assertContainsChildAttribute(Element parent, String tagName, String attributeName,
                                                     String expectedValue) {
        NodeList children = parent.getElementsByTagName(tagName);
        for (int index = 0; index < children.getLength(); index++) {
            Element child = (Element) children.item(index);
            if (expectedValue.equals(child.getAttributeNS(ANDROID_NAMESPACE, attributeName))) return;
        }
        Assert.fail("Missing " + tagName + " " + attributeName + "=" + expectedValue);
    }

    private static boolean hasAction(Element filter, String actionName) {
        NodeList actions = filter.getElementsByTagName("action");
        for (int index = 0; index < actions.getLength(); index++) {
            if (actionName.equals(((Element) actions.item(index)).getAttributeNS(ANDROID_NAMESPACE, "name"))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasHost(Element filter, String hostName) {
        NodeList dataElements = filter.getElementsByTagName("data");
        for (int index = 0; index < dataElements.getLength(); index++) {
            if (hostName.equals(((Element) dataElements.item(index)).getAttributeNS(ANDROID_NAMESPACE, "host"))) {
                return true;
            }
        }
        return false;
    }
}
