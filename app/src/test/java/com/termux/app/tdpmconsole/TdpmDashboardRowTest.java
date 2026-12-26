package com.termux.app.tdpmconsole;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TdpmDashboardRowTest {

    @Test
    public void preservesDashboardRowContract() {
        Object[][] cases = {
                {"TDPM DASHBOARD STAND-IN\nmachine disk: ok\n"},
                {""},
                {null}
        };

        for (Object[] testCase : cases) {
            assertEquals("body", TdpmDashboardRow.COLUMN);
            assertArrayEquals(new String[] {"body"}, TdpmDashboardRow.columns());
            assertArrayEquals(new Object[] {testCase[0]}, TdpmDashboardRow.values((String) testCase[0]));
        }
    }
}
