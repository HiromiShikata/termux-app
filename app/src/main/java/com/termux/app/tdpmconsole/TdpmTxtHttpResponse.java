package com.termux.app.tdpmconsole;

public final class TdpmTxtHttpResponse {

    private final int statusCode;
    private final String reasonPhrase;
    private final String contentType;
    private final String body;

    public TdpmTxtHttpResponse(int statusCode, String reasonPhrase, String contentType, String body) {
        this.statusCode = statusCode;
        this.reasonPhrase = reasonPhrase;
        this.contentType = contentType;
        this.body = body;
    }

    public int statusCode() { return statusCode; }
    public String reasonPhrase() { return reasonPhrase; }
    public String contentType() { return contentType; }
    public String body() { return body; }
}
