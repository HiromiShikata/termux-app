package com.termux.app.apkupdate;

import java.io.IOException;

public final class ExpectedSha256Resolver {

    public interface SumsSource {
        String fetch(String url) throws IOException;
    }

    private final Sha256SumsUrlResolver urlResolver;
    private final SumsSource sumsSource;
    private final Sha256SumsParser parser;

    public ExpectedSha256Resolver(Sha256SumsUrlResolver urlResolver, SumsSource sumsSource,
                                  Sha256SumsParser parser) {
        this.urlResolver = urlResolver;
        this.sumsSource = sumsSource;
        this.parser = parser;
    }

    public String resolve(String downloadUrl, String assetName) throws IOException {
        String sumsUrl = urlResolver.resolveFromAssetDownloadUrl(downloadUrl);
        if (sumsUrl == null) {
            throw new IOException("SHA-256 sums list URL could not be resolved");
        }
        String expectedSha256;
        try {
            expectedSha256 = parser.findExpectedSha256(sumsSource.fetch(sumsUrl), assetName);
        } catch (Exception exception) {
            throw new IOException("SHA-256 sums list could not be fetched or parsed", exception);
        }
        if (expectedSha256 == null || expectedSha256.isEmpty()) {
            throw new IOException("SHA-256 sums list does not contain asset " + assetName);
        }
        return expectedSha256;
    }
}
