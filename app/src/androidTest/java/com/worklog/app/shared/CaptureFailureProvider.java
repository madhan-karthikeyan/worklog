package com.worklog.app.shared;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Synthetic test-companion provider. Uses platform/Java APIs only because its independent
 * process does not have the target APK's Kotlin runtime on its classpath.
 */
public final class CaptureFailureProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    private void checkCaller() {
        Context context = getContext();
        if (context == null) throw new IllegalStateException("Provider not attached");
        try {
            int targetUid = context.getPackageManager().getApplicationInfo("com.worklog.app", 0).uid;
            int caller = Binder.getCallingUid();
            if (caller != android.os.Process.myUid() && caller != targetUid) {
                throw new SecurityException("Synthetic provider is restricted to Worklog instrumentation");
            }
        } catch (PackageManager.NameNotFoundException absent) {
            throw new SecurityException("Worklog instrumentation target is unavailable", absent);
        }
    }

    private static String source(Uri uri) {
        return uri.getPathSegments().isEmpty() ? "" : uri.getPathSegments().get(0);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) {
        checkCaller();
        String[] columns = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME};
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] values = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) values[i] = uri.getLastPathSegment();
        }
        cursor.addRow(values);
        return cursor;
    }

    @Override public String getType(Uri uri) {
        checkCaller();
        if ("corrupt-image".equals(source(uri))) return "image/png";
        if ("corrupt-pdf".equals(source(uri))) return "application/pdf";
        return "text/plain";
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        checkCaller();
        final String selected = source(uri);
        if ("revoked".equals(selected)) throw new SecurityException("Synthetic provider access expired");
        if ("missing".equals(selected)) throw new FileNotFoundException("Synthetic source removed");
        if (!"r".equals(mode)) throw new FileNotFoundException("Synthetic content is read-only");
        final ParcelFileDescriptor[] pipe;
        try { pipe = ParcelFileDescriptor.createPipe(); }
        catch (IOException failure) {
            FileNotFoundException wrapped = new FileNotFoundException("Could not create synthetic pipe");
            wrapped.initCause(failure);
            throw wrapped;
        }
        Thread writer = new Thread(() -> {
            try (ParcelFileDescriptor.AutoCloseOutputStream output =
                         new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) {
                if ("slow".equals(selected) || "oversized".equals(selected)) {
                    byte[] chunk = new byte[64 * 1024];
                    Arrays.fill(chunk, (byte) 7);
                    long remaining = 50L * 1024 * 1024 + 1;
                    while (remaining > 0) {
                        int count = (int) Math.min(chunk.length, remaining);
                        output.write(chunk, 0, count);
                        remaining -= count;
                        if ("slow".equals(selected)) Thread.sleep(20);
                    }
                } else output.write("Synthetic provider evidence".getBytes(StandardCharsets.UTF_8));
            } catch (IOException expectedClosedReader) {
                // Bounded or cancelled imports close their pipe before the writer completes.
            } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        }, "Worklog synthetic capture source");
        writer.setDaemon(true);
        writer.start();
        return pipe[0];
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { throw new UnsupportedOperationException(); }
}
