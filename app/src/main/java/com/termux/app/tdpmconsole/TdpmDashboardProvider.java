package com.termux.app.tdpmconsole;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

import com.termux.app.diagnostics.DiagnosticEventLogHolder;
import com.termux.app.sessiondefinition.HttpSessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionAccessTokenSwitchDiagnosticsRecorder;
import com.termux.app.sessiondefinition.SessionDefinitionDocumentFetcher;
import com.termux.app.sessiondefinition.SessionDefinitionStoredUrlRotator;
import com.termux.app.sessiondefinition.SessionDefinitionUrlStore;
import com.termux.app.sessiondefinition.TermuxSessionDefinitionUrlStore;

public final class TdpmDashboardProvider extends ContentProvider {

    public static final String AUTHORITY = "com.termux.tdpmdashboard";
    public static final String BODY_COLUMN = "body";

    private TdpmDashboardQuery dashboardQuery;

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
                        String sortOrder) {
        if (!AUTHORITY.equals(uri.getAuthority()) || !"/dashboard".equals(uri.getPath())) {
            throw new IllegalArgumentException("Unknown dashboard URI");
        }
        if (dashboardQuery == null) {
            SessionDefinitionUrlStore urlStore = new TermuxSessionDefinitionUrlStore(getContext());
            SessionDefinitionDocumentFetcher fetcher = new HttpSessionDefinitionDocumentFetcher(
                new SessionDefinitionStoredUrlRotator(urlStore,
                    new SessionDefinitionAccessTokenSwitchDiagnosticsRecorder(
                        DiagnosticEventLogHolder.getInstance(), System::currentTimeMillis)));
            dashboardQuery = new TdpmDashboardQuery(
                urlStore, fetcher, new TdpmDashboardFailureDiagnosticsRecorder());
        }
        String body = dashboardQuery.readBody(getCallingPackage());
        MatrixCursor cursor = new MatrixCursor(new String[] {BODY_COLUMN});
        cursor.addRow(new Object[] {body});
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "text/plain";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }
}
