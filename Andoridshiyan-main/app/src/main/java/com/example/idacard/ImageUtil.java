package com.example.idacard;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import java.io.ByteArrayOutputStream;

public class ImageUtil {

    public static Bitmap decodeSampledBitmapFromFile(String path, int reqWidth, int reqHeight) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);

        int sample = calculateInSampleSize(options, reqWidth, reqHeight);
        options.inSampleSize = sample;
        options.inJustDecodeBounds = false;

        return BitmapFactory.decodeFile(path, options);
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        int inSampleSize = 1;
        int originW = options.outWidth;
        int originH = options.outHeight;

        if (originH > reqHeight || originW > reqWidth) {
            int halfW = originW >> 1;
            int halfH = originH >> 1;

            while ((halfH / inSampleSize) >= reqHeight &&
                    (halfW / inSampleSize) >= reqWidth) {
                inSampleSize = inSampleSize << 1;
            }
        }
        return inSampleSize;
    }

    public static String bitmapToBase64(Bitmap bitmap) {
        ByteArrayOutputStream baos = null;
        try {
            baos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
            byte[] data = baos.toByteArray();
            return Base64.encodeToString(data, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }
}
