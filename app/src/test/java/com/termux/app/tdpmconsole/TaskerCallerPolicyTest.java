package com.termux.app.tdpmconsole;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TaskerCallerPolicyTest {

    @Test
    public void identifiesOnlyTheExactTaskerPackage() {
        Object[][] cases = {
                {null, false},
                {"", false},
                {"net.dinglisch.android.taskerm", true},
                {"NET.DINGLISCH.ANDROID.TASKERM", false},
                {"net.dinglisch.android.taskerm.debug", false},
                {"net.dinglisch.android.taskerm ", false},
                {"com.termux", false}
        };

        assertEquals("net.dinglisch.android.taskerm", TaskerCallerPolicy.TASKER_PACKAGE);
        for (Object[] testCase : cases) {
            assertEquals(testCase[1], TaskerCallerPolicy.isTasker((String) testCase[0]));
        }
    }
}
