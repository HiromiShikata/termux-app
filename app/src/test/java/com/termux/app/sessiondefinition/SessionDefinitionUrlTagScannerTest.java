package com.termux.app.sessiondefinition;

import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SessionDefinitionUrlTagScannerTest {

    @Test
    public void emitsEachOccurrenceOnceAndNormalizesWhitespace() {
        SessionDefinitionUrlTagScanner scanner = new SessionDefinitionUrlTagScanner();
        String first = "<session-definition-url> https://console.test:9443/in-\ntmux-by-human/index.v4.json?k=one </session-definition-url>";
        String second = "<session-definition-url>https://console.test:9443/in-tmux-by-human/index.v4.json?k=two</session-definition-url>";

        Assert.assertEquals(Collections.singletonList("https://console.test:9443/in-tmux-by-human/index.v4.json?k=one"), scanner.newUrls(first));
        Assert.assertEquals(Collections.emptyList(), scanner.newUrls(first));
        Assert.assertEquals(Arrays.asList(
            "https://console.test:9443/in-tmux-by-human/index.v4.json?k=two"), scanner.newUrls(first + second));
    }

    @Test
    public void skipsEmptyTagValue() {
        Assert.assertEquals(Collections.emptyList(), new SessionDefinitionUrlTagScanner().newUrls(
            "<session-definition-url> \n </session-definition-url>"));
    }
}
