package com.palmscan.app.service;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Saves palm and finger Bitmaps to the "Finger Data" folder in external
 * storage.
 *
 * Filename format (matching web app spec):
 * Palm: Left_Hand_20260224_153022.png
 * Finger: Left_Hand_Index_Finger_20260224_153145.jpg
 */
public class StorageService {

    private static final String ROOT_FOLDER = "Finger Data";
    private final File rootDir;

    public StorageService(Context context) {
        File pictures = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        rootDir = new File(pictures, ROOT_FOLDER);
        if (!rootDir.exists())
            rootDir.mkdirs();
    }

    /** Build palm filename: Left_Hand_yyyyMMdd_HHmmss.png */
    public static String buildPalmFilename(String handedness) {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return handedness + "_Hand_" + ts + ".png";
    }

    /** Build finger filename: Left_Hand_Index_Finger_yyyyMMdd_HHmmss.jpg */
    public static String buildFingerFilename(String handedness, String fingerName) {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return handedness + "_Hand_" + fingerName + "_Finger_" + ts + ".jpg";
    }

    /**
     * Save a Bitmap to the Finger Data folder.
     * 
     * @param bitmap   the image to save
     * @param filename the target filename (with extension)
     * @return absolute path to the saved file, or null on failure
     */
    public String save(Bitmap bitmap, String filename) {
        File out = new File(rootDir, filename);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            boolean isPng = filename.toLowerCase(Locale.US).endsWith(".png");
            Bitmap.CompressFormat fmt = isPng ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG;
            bitmap.compress(fmt, 92, fos);
            fos.flush();
            return out.getAbsolutePath();
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    public File getRootDir() {
        return rootDir;
    }
}
