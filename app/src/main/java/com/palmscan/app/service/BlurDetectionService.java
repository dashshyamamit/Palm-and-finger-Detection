package com.palmscan.app.service;

import android.graphics.Bitmap;

/**
 * Detects blur using a Laplacian filter and computing variance of the result.
 * Higher variance = sharper image. Standard threshold: variance < 200 = blurry.
 * Ported from the Spring BlurDetectionService (java-service).
 */
public class BlurDetectionService {

    public static final double BLUR_THRESHOLD = 200.0;

    // 3×3 Laplacian kernel
    private static final float[] LAPLACIAN_KERNEL = {
            -1f, -1f, -1f,
            -1f, 8f, -1f,
            -1f, -1f, -1f
    };

    /**
     * Compute the Laplacian variance of a Bitmap (grayscale).
     * Works on a downscaled version (max 160px wide) for speed.
     *
     * @return variance score — higher means sharper
     */
    public double computeBlurScore(Bitmap bitmap) {
        // Downscale for speed
        int targetW = Math.min(bitmap.getWidth(), 160);
        int targetH = (int) (bitmap.getHeight() * ((double) targetW / bitmap.getWidth()));
        Bitmap small = Bitmap.createScaledBitmap(bitmap, targetW, targetH, false);

        int w = small.getWidth();
        int h = small.getHeight();

        // Convert to grayscale float array
        float[] gray = new float[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int pixel = small.getPixel(x, y);
                int r = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int b = pixel & 0xFF;
                gray[y * w + x] = (float) (0.299 * r + 0.587 * g + 0.114 * b);
            }
        }

        // Apply Laplacian (manual convolution for single-channel)
        double lapSum = 0;
        double lapSum2 = 0;
        int count = 0;
        int[] kx = { -1, 0, 1, -1, 0, 1, -1, 0, 1 };
        int[] ky = { -1, -1, -1, 0, 0, 0, 1, 1, 1 };
        float[] kw = LAPLACIAN_KERNEL;

        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                float lap = 0;
                for (int k = 0; k < 9; k++) {
                    int nx = x + kx[k];
                    int ny = y + ky[k];
                    lap += gray[ny * w + nx] * kw[k];
                }
                lapSum += lap;
                lapSum2 += lap * lap;
                count++;
            }
        }

        if (!small.isRecycled() && small != bitmap)
            small.recycle();

        if (count == 0)
            return 0;
        double mean = lapSum / count;
        double variance = lapSum2 / count - mean * mean;
        return Math.max(0, variance);
    }

    /** Returns a qualitative focus distance label based on blur score. */
    public String focusDistanceLabel(double blurScore) {
        if (blurScore > 1500)
            return "Near (Clear)";
        if (blurScore > 400)
            return "Normal";
        return "Far (Blurry)";
    }

    public boolean isBlurry(double blurScore) {
        return blurScore < BLUR_THRESHOLD;
    }
}
