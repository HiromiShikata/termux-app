package com.termux.app.apkupdate;

import android.content.Context;

import androidx.preference.PreferenceManager;
import androidx.work.NetworkType;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class ApkUpdateCheckWorkerExistingBehaviorTest {

    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear().commit();
        WorkManagerTestInitHelper.initializeTestWorkManager(context);
    }

    @Test
    public void scheduleEnqueuesOneEnqueuedPeriodicWorkNamedApkUpdatePeriodicCheckRequiringNetwork() throws Exception {
        ApkUpdateCheckWorker.schedule(context);

        List<WorkInfo> infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("ApkUpdatePeriodicCheck").get();
        Assert.assertEquals(1, infos.size());
        Assert.assertEquals(WorkInfo.State.ENQUEUED, infos.get(0).getState());
        Assert.assertNotNull(infos.get(0).getPeriodicityInfo());
        Assert.assertEquals(NetworkType.CONNECTED, infos.get(0).getConstraints().getRequiredNetworkType());
    }

    @Test
    public void scheduleKeepsTheWorkNameConstant() {
        Assert.assertEquals("ApkUpdatePeriodicCheck", ApkUpdateCheckWorker.WORK_NAME);
    }
}
