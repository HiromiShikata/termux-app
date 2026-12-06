package com.termux.app.link;

import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ChromeCustomTabUrlOpenerPackageSelectionTest {

    private static final class PackageSelectionCase {
        final boolean chromeSupportsCustomTabs;
        final String defaultCustomTabsProviderPackageName;
        final String expectedPackageName;

        PackageSelectionCase(boolean chromeSupportsCustomTabs, String defaultCustomTabsProviderPackageName,
                             String expectedPackageName) {
            this.chromeSupportsCustomTabs = chromeSupportsCustomTabs;
            this.defaultCustomTabsProviderPackageName = defaultCustomTabsProviderPackageName;
            this.expectedPackageName = expectedPackageName;
        }
    }

    private static final List<PackageSelectionCase> PACKAGE_SELECTION_CASES = Arrays.asList(
        new PackageSelectionCase(true, "x.provider", "com.android.chrome"),
        new PackageSelectionCase(true, null, "com.android.chrome"),
        new PackageSelectionCase(false, "x.provider", "x.provider"),
        new PackageSelectionCase(false, null, null)
    );

    @Test
    public void selectPackageNamePrefersChromeThenTheDefaultProvider() {
        for (PackageSelectionCase testCase : PACKAGE_SELECTION_CASES) {
            String description = "chrome=" + testCase.chromeSupportsCustomTabs
                + " provider=" + testCase.defaultCustomTabsProviderPackageName;

            Assert.assertEquals(description, testCase.expectedPackageName,
                ChromeCustomTabUrlOpener.selectPackageName(
                    testCase.chromeSupportsCustomTabs, testCase.defaultCustomTabsProviderPackageName));
        }
    }
}
