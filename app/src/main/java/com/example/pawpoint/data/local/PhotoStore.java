package com.example.pawpoint.data.local;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Log;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Copies picked pet photos into app-private storage and loads them at a safe size.
 * No photo ever leaves the phone (Stage 6).
 */
public final class PhotoStore {

    private static final String TAG = "PhotoStore";
    private static final String PET_DIR = "pet_photos";
    private static final String CAMERA_DIR = "camera";

    private PhotoStore() {
    }

    public static File createCameraFile(Context context) throws IOException {
        File dir = new File(context.getCacheDir(), CAMERA_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Could not create camera folder");
        }
        return File.createTempFile("capture_", ".jpg", dir);
    }

    public static Uri contentUriFor(Context context, File file) {
        return FileProvider.getUriForFile(context,
                context.getPackageName() + ".fileprovider", file);
    }

    /** Saves a gallery/content image into app-private pet photo storage. */
    public static String importFromUri(Context context, Uri uri) throws IOException {
        if (uri == null) {
            throw new IOException("No image selected");
        }
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IOException("Could not open image");
            }
            return copyToPetStorage(context, in);
        }
    }

    /** Saves a camera cache file into app-private pet photo storage. */
    public static String importFromFile(Context context, File source) throws IOException {
        if (source == null || !source.exists()) {
            throw new IOException("No camera photo");
        }
        try (InputStream in = new FileInputStream(source)) {
            return copyToPetStorage(context, in);
        }
    }

    private static String copyToPetStorage(Context context, InputStream in) throws IOException {
        File dir = new File(context.getFilesDir(), PET_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Could not create photo folder");
        }
        File dest = File.createTempFile("pet_", ".jpg", dir);
        try (OutputStream out = new FileOutputStream(dest)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        } catch (IOException e) {
            if (!dest.delete()) {
                Log.w(TAG, "Could not remove partial photo");
            }
            throw e;
        }
        return dest.getAbsolutePath();
    }

    /**
     * Loads a local pet photo, downscaled so large camera pictures do not use too much memory.
     * Returns null when the path is empty, missing or not a readable image.
     */
    public static Bitmap loadFromPath(String path, int maxSize) {
        if (path == null || path.trim().isEmpty()) {
            return null;
        }
        File file = new File(path);
        if (!file.isFile() || !file.canRead()) {
            return null;
        }
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize);
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            int orientation = readFileOrientation(file.getAbsolutePath());
            return applyOrientation(scaleDown(bitmap, maxSize), orientation);
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not load pet photo", e);
            return null;
        }
    }

    /** Loads an image URI for OCR without copying it permanently. */
    public static Bitmap loadFromUri(Context context, Uri uri, int maxSize) {
        if (uri == null) {
            return null;
        }
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    return null;
                }
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize);
            Bitmap bitmap;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    return null;
                }
                bitmap = BitmapFactory.decodeStream(in, null, opts);
            }
            int orientation = readUriOrientation(context, uri);
            return applyOrientation(scaleDown(bitmap, maxSize), orientation);
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Could not load image for OCR", e);
            return null;
        }
    }

    /** Reads EXIF rotation from a local photo; missing EXIF means no rotation. */
    private static int readFileOrientation(String path) {
        try {
            return new ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException | RuntimeException e) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    /** Reads EXIF rotation from a picked content URI; unsupported URIs mean no rotation. */
    private static int readUriOrientation(Context context, Uri uri) {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return ExifInterface.ORIENTATION_NORMAL;
            }
            return new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException | RuntimeException e) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    /** Rotates/flips a bitmap so camera and gallery photos are upright before OCR or display. */
    private static Bitmap applyOrientation(Bitmap source, int orientation) {
        if (source == null) {
            return null;
        }
        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                matrix.setScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.setRotate(180f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                matrix.setScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                matrix.setRotate(90f);
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.setRotate(90f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                matrix.setRotate(270f);
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.setRotate(270f);
                break;
            default:
                return source;
        }
        try {
            Bitmap rotated = Bitmap.createBitmap(source, 0, 0,
                    source.getWidth(), source.getHeight(), matrix, true);
            if (rotated != source) {
                source.recycle();
            }
            return rotated;
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not rotate photo", e);
            return source;
        }
    }

    private static int sampleSize(int width, int height, int maxSize) {
        int sample = 1;
        int largest = Math.max(width, height);
        while (largest / (sample * 2) >= maxSize) {
            sample *= 2;
        }
        return sample;
    }

    private static Bitmap scaleDown(Bitmap source, int maxSize) {
        if (source == null) {
            return null;
        }
        int width = source.getWidth();
        int height = source.getHeight();
        if (width <= maxSize && height <= maxSize) {
            return source;
        }
        float ratio = Math.min((float) maxSize / width, (float) maxSize / height);
        int newWidth = Math.max(1, Math.round(width * ratio));
        int newHeight = Math.max(1, Math.round(height * ratio));
        Bitmap scaled = Bitmap.createScaledBitmap(source, newWidth, newHeight, true);
        if (scaled != source) {
            source.recycle();
        }
        return scaled;
    }

    /** Deletes only files inside PawPoint's own pet photo folder. */
    public static void deleteOwnedPhoto(Context context, String path) {
        if (context == null || path == null || path.trim().isEmpty()) {
            return;
        }
        try {
            File dir = new File(context.getFilesDir(), PET_DIR).getCanonicalFile();
            File file = new File(path).getCanonicalFile();
            if (file.getPath().startsWith(dir.getPath() + File.separator)) {
                if (file.exists() && !file.delete()) {
                    Log.w(TAG, "Could not delete old pet photo");
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "Could not check photo path", e);
        }
    }

    public static void deleteTempFile(File file) {
        if (file != null && file.exists() && !file.delete()) {
            Log.w(TAG, "Could not delete camera temp file");
        }
    }
}
