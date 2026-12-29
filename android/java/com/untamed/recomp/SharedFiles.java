package com.untamed.recomp;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Lets the app that the player chose to share with read the support pack, and nothing else. */
public final class SharedFiles extends ContentProvider {
    static final String TYPE = "application/zip";

    static Uri of(Context context, File pack) {
        return new Uri.Builder().scheme("content").authority(context.getPackageName() + ".shared").appendPath(pack.getName()).build();
    }

    /** By its plain name, in the one folder. */
    private File find(Uri uri) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        File[] files = new File(getContext().getCacheDir(), SupportPack.FOLDER).listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().equals(name)) {
                    return file;
                }
            }
        }
        throw new FileNotFoundException(name);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) {
            throw new FileNotFoundException("only to read");
        }
        return ParcelFileDescriptor.open(find(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] columns, String where, String[] with, String order) {
        try {
            File file = find(uri);
            MatrixCursor rows = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            rows.addRow(new Object[] {file.getName(), file.length()});
            return rows;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return TYPE;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String where, String[] with) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String where, String[] with) {
        throw new UnsupportedOperationException();
    }
}
