package com.termux.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import android.app.Application;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class AndroidManifestDashboardProviderAbsenceTest {

    @Test
    public void mergedManifestDoesNotDeclareDashboardProvider() throws PackageManager.NameNotFoundException {
        Application application = RuntimeEnvironment.getApplication();
        PackageManager packageManager = application.getPackageManager();
        String packageName = application.getPackageName();

        assertNull(packageManager.resolveContentProvider("com.termux.tdpmdashboard", 0));

        ProviderInfo[] providers = packageManager.getPackageInfo(packageName, PackageManager.GET_PROVIDERS).providers;
        if (providers != null) {
            for (ProviderInfo provider : providers) {
                assertFalse("com.termux.tdpmdashboard".equals(provider.authority));
            }
        }
    }
}
