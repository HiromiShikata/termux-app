package com.termux.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class BootstrapCompletionSequenceTest {

    @Test
    public void runsBootstrapCompletionCasesInOrder() throws Throwable {
        List<BootstrapCompletionCase> cases = Arrays.asList(
            new BootstrapCompletionCase("normal completion", false,
                Arrays.asList("create", "eager", "route"), null, null),
            new BootstrapCompletionCase("create failure", true,
                Arrays.asList("create"), IllegalStateException.class, "create failed"));

        for (BootstrapCompletionCase testCase : cases) {
            List<String> callOrder = new ArrayList<>();
            Runnable createStartupSessions = () -> {
                callOrder.add("create");
                if (testCase.createFails) throw new IllegalStateException("create failed");
            };
            Runnable eagerLoadAllSessions = () -> callOrder.add("eager");
            Runnable routePendingInboundBrowserUrl = () -> callOrder.add("route");

            try {
                BootstrapCompletionSequence.run(
                    createStartupSessions, eagerLoadAllSessions, routePendingInboundBrowserUrl);
                if (testCase.expectedExceptionType != null) {
                    fail(testCase.name + " must propagate the create failure");
                }
            } catch (Throwable exception) {
                if (testCase.expectedExceptionType == null) throw exception;
                assertEquals(testCase.name, testCase.expectedExceptionType, exception.getClass());
                assertEquals(testCase.name, testCase.expectedExceptionMessage, exception.getMessage());
            }

            assertEquals(testCase.name, testCase.expectedCallOrder, callOrder);
        }
    }

    private static final class BootstrapCompletionCase {

        private final String name;
        private final boolean createFails;
        private final List<String> expectedCallOrder;
        private final Class<? extends Throwable> expectedExceptionType;
        private final String expectedExceptionMessage;

        private BootstrapCompletionCase(String name, boolean createFails, List<String> expectedCallOrder,
                                        Class<? extends Throwable> expectedExceptionType,
                                        String expectedExceptionMessage) {
            this.name = name;
            this.createFails = createFails;
            this.expectedCallOrder = expectedCallOrder;
            this.expectedExceptionType = expectedExceptionType;
            this.expectedExceptionMessage = expectedExceptionMessage;
        }
    }
}
