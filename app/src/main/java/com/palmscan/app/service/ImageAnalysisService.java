package com.palmscan.app.service;

import android.graphics.Bitmap;

/**
 * Orchestrates BlurDetectionService + BrightnessService for a captured frame.
 */
public class ImageAnalysisService {

    private final BlurDetectionService blurService;
    private final BrightnessService brightnessService;

    public ImageAnalysisService() {
        this.blurService = new BlurDetectionService();
        this.brightnessService = new BrightnessService();
    }

    /** Result POJO returned for every analysed frame */
    public static class AnalysisResult {
        public final double brightnessScore;
        public final double blurScore;
        public final String lightType;
        public final String focusDistance;
        public final boolean isBlurry;
        public final int width;
        public final int height;

        public AnalysisResult(double brightnessScore, double blurScore,
                String lightType, String focusDistance,
                boolean isBlurry, int width, int height) {
            this.brightnessScore = brightnessScore;
            this.blurScore = blurScore;
            this.lightType = lightType;
            this.focusDistance = focusDistance;
            this.isBlurry = isBlurry;
            this.width = width;
            this.height = height;
        }
    }

    /**
     * Analyse a Bitmap and return a full AnalysisResult.
     */
    public AnalysisResult analyse(Bitmap bitmap) {
        double brightness = brightnessService.computeBrightness(bitmap);
        double blurScore = blurService.computeBlurScore(bitmap);
        String lightType = brightnessService.classifyLightType(brightness);
        String focusDist = blurService.focusDistanceLabel(blurScore);
        boolean blurry = blurService.isBlurry(blurScore);

        // Round to 1 dp
        brightness = Math.round(brightness * 10.0) / 10.0;
        blurScore = Math.round(blurScore * 10.0) / 10.0;

        return new AnalysisResult(brightness, blurScore, lightType, focusDist,
                blurry, bitmap.getWidth(), bitmap.getHeight());
    }
}
