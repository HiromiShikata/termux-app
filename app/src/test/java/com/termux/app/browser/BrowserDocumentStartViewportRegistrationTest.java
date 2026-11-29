package com.termux.app.browser;

import java.util.ArrayList;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

public class BrowserDocumentStartViewportRegistrationTest {

    @Test
    public void resolvesRegistrationAcrossSupportRegistrationAndViewportCases() {
        RegistrationCase[] cases = {
            new RegistrationCase(true, false, BrowserDesktopViewport.INJECTION_SCRIPT,
                BrowserDesktopViewport.INJECTION_SCRIPT, 1, 0),
            new RegistrationCase(true, true, BrowserDesktopViewport.INJECTION_SCRIPT,
                null, 1, 1),
            new RegistrationCase(false, false, BrowserDesktopViewport.INJECTION_SCRIPT,
                null, 0, 0),
            new RegistrationCase(false, true, BrowserDesktopViewport.INJECTION_SCRIPT,
                null, 0, 0),
            new RegistrationCase(true, false, null, null, 1, 0),
            new RegistrationCase(true, true, null, null, 1, 1),
            new RegistrationCase(false, false, null, null, 0, 0),
            new RegistrationCase(false, true, null, null, 0, 0)
        };

        for (RegistrationCase testCase : cases) {
            RecordingRegistrar registrar = new RecordingRegistrar(testCase.throwsOnRegister);
            RecordingFailureReporter failureReporter = new RecordingFailureReporter();

            String result = BrowserDocumentStartViewportRegistration.registeredScript(
                testCase.viewportScript,
                testCase.documentStartSupported,
                registrar,
                failureReporter);

            String caseName = testCase.caseName();
            Assert.assertEquals(caseName, testCase.expectedResult, result);
            Assert.assertEquals(caseName, testCase.expectedRegistrarCalls, registrar.scripts.size());
            if (testCase.expectedRegistrarCalls == 1) {
                Assert.assertTrue(caseName,
                    registrar.scripts.get(0).contains(BrowserSettingsLinkInterceptScript.source()));
                if (testCase.viewportScript != null) {
                    Assert.assertTrue(caseName,
                        registrar.scripts.get(0).startsWith(testCase.viewportScript + "\n"));
                }
            }
            Assert.assertEquals(caseName, testCase.expectedFailureReports,
                failureReporter.exceptions.size());
            if (testCase.throwsOnRegister) {
                Assert.assertSame(caseName, registrar.exception, failureReporter.exceptions.get(0));
            }
        }
    }

    private static final class RegistrationCase {
        private final boolean documentStartSupported;
        private final boolean throwsOnRegister;
        private final String viewportScript;
        private final String expectedResult;
        private final int expectedRegistrarCalls;
        private final int expectedFailureReports;

        private RegistrationCase(boolean documentStartSupported, boolean throwsOnRegister,
                String viewportScript, String expectedResult, int expectedRegistrarCalls,
                int expectedFailureReports) {
            this.documentStartSupported = documentStartSupported;
            this.throwsOnRegister = throwsOnRegister;
            this.viewportScript = viewportScript;
            this.expectedResult = expectedResult;
            this.expectedRegistrarCalls = expectedRegistrarCalls;
            this.expectedFailureReports = expectedFailureReports;
        }

        private String caseName() {
            return "supported=" + documentStartSupported + ", throws=" + throwsOnRegister
                + ", viewport=" + (viewportScript == null ? "mobile" : "desktop");
        }
    }

    private static final class RecordingRegistrar
            implements BrowserDocumentStartViewportRegistration.Registrar {
        private final boolean throwsOnRegister;
        private final List<String> scripts = new ArrayList<>();
        private RuntimeException exception;

        private RecordingRegistrar(boolean throwsOnRegister) {
            this.throwsOnRegister = throwsOnRegister;
        }

        @Override
        public void register(String combinedScript) {
            scripts.add(combinedScript);
            if (throwsOnRegister) {
                exception = new RuntimeException("registration failed");
                throw exception;
            }
        }
    }

    private static final class RecordingFailureReporter
            implements BrowserDocumentStartViewportRegistration.FailureReporter {
        private final List<RuntimeException> exceptions = new ArrayList<>();

        @Override
        public void report(RuntimeException exception) {
            exceptions.add(exception);
        }
    }
}
