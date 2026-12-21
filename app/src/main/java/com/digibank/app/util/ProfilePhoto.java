package com.digibank.app.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.widget.ImageView;

import com.digibank.app.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;

/**
 * Per-user profile photo, kept only in the app's private storage (never uploaded).
 * The picked image is decoded, rotated by its EXIF orientation, centre-cropped to a square, scaled to 512 px and
 * re-encoded as JPEG, so GPS and other EXIF metadata of the original are not kept.
 */
public final class ProfilePhoto {
    private static final int SIZE = 512;
    private static final long MAX_BYTES = 25L * 1024 * 1024;   // refuse absurdly large inputs
    private ProfilePhoto() {}

    private static File file(Context c, String user) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(user.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12; i++) sb.append(String.format("%02x", h[i]));
            File dir = new File(c.getFilesDir(), "profile");
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            return new File(dir, sb + ".jpg");
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** Decode, crop and store the picked image. Blocking: call from a background thread. */
    public static boolean save(Context c, String user, Uri src) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(src)) {
                if (in == null) return false;
                BitmapFactory.decodeStream(in, null, o);
            }
            if (o.outWidth <= 0 || o.outHeight <= 0 || (long) o.outWidth * o.outHeight * 4 > MAX_BYTES * 4) return false;
            int sample = 1;
            while (Math.min(o.outWidth, o.outHeight) / (sample * 2) >= SIZE) sample *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = sample;
            Bitmap bmp;
            try (InputStream in = c.getContentResolver().openInputStream(src)) {
                if (in == null) return false;
                bmp = BitmapFactory.decodeStream(in, null, d);
            }
            if (bmp == null) return false;

            int rotation = 0;
            try (InputStream in = c.getContentResolver().openInputStream(src)) {
                if (in != null) {
                    int ori = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (ori == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
                }
            } catch (Exception ignored) { /* no EXIF: keep as is */ }

            int side = Math.min(bmp.getWidth(), bmp.getHeight());
            Matrix m = new Matrix();
            m.postRotate(rotation);
            float scale = SIZE / (float) side;
            if (scale < 1f) m.postScale(scale, scale);
            Bitmap sq = Bitmap.createBitmap(bmp, (bmp.getWidth() - side) / 2, (bmp.getHeight() - side) / 2, side, side, m, true);

            File out = file(c, user);
            File tmp = new File(out.getParentFile(), out.getName() + ".tmp");
            try (FileOutputStream fo = new FileOutputStream(tmp)) {
                if (!sq.compress(Bitmap.CompressFormat.JPEG, 85, fo)) return false;
            }
            //noinspection ResultOfMethodCallIgnored
            out.delete();
            return tmp.renameTo(out);
        } catch (Throwable t) { return false; }
    }

    public static Bitmap load(Context c, String user) {
        File f = file(c, user);
        return f.exists() ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
    }

    public static boolean exists(Context c, String user) { return file(c, user).exists(); }

    public static void remove(Context c, String user) {
        //noinspection ResultOfMethodCallIgnored
        file(c, user).delete();
    }

    /** Shows the user's photo in a round ImageView, or the Naro logo when none is set. */
    public static void bind(ImageView iv, Context c, String user) {
        Bitmap b = user == null || user.isEmpty() ? null : load(c, user);
        if (b != null) {
            iv.setPadding(0, 0, 0, 0);
            iv.setImageBitmap(b);
        } else {
            int p = Math.round(6 * c.getResources().getDisplayMetrics().density);
            iv.setPadding(p, p, p, p);
            iv.setImageResource(R.drawable.naro_logo);
        }
    }
}
