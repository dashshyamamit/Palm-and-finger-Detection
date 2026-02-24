package com.palmscan.app.service;

import android.graphics.Bitmap;

/**
 * Computes the average luminance of a Bitmap using ITU-R BT.601 luma formula.
 * Returns a score 0–255, and classifies light type.
 * Ported from the Spring BrightnessService (java-service).
 */
public class BrightnessService {

    public static final double LOW_THRESHOLD = 60.0;
    public static final double BRIGHT_THRESHOLD = 200.0;

    /**
     * Compute average brightness of a Bitmap. Samples every 2nd pixel for
     * performance.
     *
     * @return brightness score 0.0–255.0
     */
    public double computeBrightness(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        long totalLuma = 0;
        long pixelCount = 0;

        for (int y = 0; y < height; y += 2) {
            for (int x = 0; x < width; x += 2) {
                int pixel = bitmap.getPixel(x, y);
                int r = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int b = pixel & 0xFF;
                double luma = 0.299 * r + 0.587 * g + 0.114 * b;
                totalLuma += (long) luma;
                pixelCount++;
            }
        }

        return pixelCount > 0 ? (double) totalLuma / pixelCount : 0.0;
    }

    /** Classify light type based on brightness score. */
    public String classifyLightType(double brightness) {
        if (brightness < LOW_THRESHOLD)
            return "low";
        if (brightness > BRIGHT_THRESHOLD)
            return "bright";
        return "normal";
    }
}
