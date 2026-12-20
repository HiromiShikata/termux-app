package com.termux.app.sessiondefinition;

public interface SessionDefinitionUrlValidator {

    SessionDefinitionUrlProbeResult probe(String url);
}
