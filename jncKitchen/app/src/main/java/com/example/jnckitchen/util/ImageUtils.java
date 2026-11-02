package com.example.jnckitchen.util;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Turns a gallery photo into a tiny profile picture stored as text in Firestore
 * (users/{uid}.avatar), so we do not need Firebase Storage.
 */
public final class ImageUtils {

    private static final int AVATAR_SIZE = 200; // pixels (square)
    private static final int JPEG_QUALITY = 70;

    private ImageUtils() {}

    /**
     * Gallery image -> small square JPEG -> Base64 text (about 10-25 KB).
     * Does disk work, so call it from a background thread (Dispatchers.IO).
     */
    public static String uriToAvatarBase64(Context context, Uri uri) throws IOException {
        ContentResolver resolver = context.getContentResolver();

        // 1. Read only the image size (cheap, no pixels loaded)
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open the image");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("This file is not a valid image");
        }

        // 2. Decode a smaller version so big photos do not run out of memory
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, AVATAR_SIZE);
        Bitmap decoded;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open the image");
            decoded = BitmapFactory.decodeStream(in, null, options);
        }
        if (decoded == null) throw new IOException("Cannot read the image");

        // 3. Crop the centre to a square, then scale to 200 x 200
        int side = Math.min(decoded.getWidth(), decoded.getHeight());
        int x = (decoded.getWidth() - side) / 2;
        int y = (decoded.getHeight() - side) / 2;
        Bitmap square = Bitmap.createBitmap(decoded, x, y, side, side);
        Bitmap scaled = Bitmap.createScaledBitmap(square, AVATAR_SIZE, AVATAR_SIZE, true);

        // 4. Compress to JPEG and turn the bytes into text
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    /** The saved avatar text -> a Bitmap for an ImageView. Returns null if empty or invalid. */
    public static Bitmap base64ToBitmap(String base64) {
        if (base64 == null || base64.isEmpty()) return null;
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int sampleSize(int width, int height, int target) {
        int sample = 1;
        while (width / (sample * 2) >= target && height / (sample * 2) >= target) {
            sample *= 2;
        }
        return sample;
    }
}