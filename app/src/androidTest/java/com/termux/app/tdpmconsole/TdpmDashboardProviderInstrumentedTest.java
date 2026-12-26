package com.termux.app.tdpmconsole;

import static org.junit.Assert.fail;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TdpmDashboardProviderInstrumentedTest {

    private static final Uri DASHBOARD_URI =
        Uri.parse("content://com.termux.tdpmdashboard/dashboard");

    private static final Uri OTHER_URI =
        Uri.parse("content://com.termux.tdpmdashboard/other");

    @Test
    public void dashboardQueryFromTheTestPackageThrowsSecurityException() {
        ContentResolver contentResolver = InstrumentationRegistry.getInstrumentation()
            .getTargetContext().getContentResolver();

        try {
            Cursor cursor = contentResolver.query(DASHBOARD_URI, null, null, null, null);
            if (cursor != null) {
                cursor.close();
            }
            fail("dashboard query from the test package must throw SecurityException");
        } catch (SecurityException expected) {
        }
    }

    @Test
    public void queryToAnUnknownDashboardPathIsNotServed() {
        ContentResolver contentResolver = InstrumentationRegistry.getInstrumentation()
            .getTargetContext().getContentResolver();

        try {
            Cursor cursor = contentResolver.query(OTHER_URI, null, null, null, null);
            if (cursor == null) {
                return;
            }
            cursor.close();
            fail("unknown dashboard path must not return a cursor");
        } catch (IllegalArgumentException expected) {
        }
    }
}
