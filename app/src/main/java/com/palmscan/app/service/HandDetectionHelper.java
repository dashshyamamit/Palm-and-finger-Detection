package com.palmscan.app.service;

import android.content.Context;
import android.graphics.Bitmap;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;

/**
 * Wraps MediaPipe Tasks HandLandmarker for on-device hand detection.
 * Model file: hand_landmarker.task must be placed in app/src/main/assets/
 */
public class HandDetectionHelper {

    private HandLandmarker handLandmarker;
    private final MinutiaeExtractor minutiaeExtractor = new MinutiaeExtractor();

    public static class HandResult {
        public final HandLandmarkerResult raw;
        public final String handedness; // "Left" or "Right" (null if no hand)
        public final int fingerCount;
        public final boolean dorsalSide;
        public final boolean handDetected;

        public HandResult(HandLandmarkerResult raw, String handedness,
                int fingerCount, boolean dorsalSide) {
            this.raw = raw;
            this.handedness = handedness;
            this.fingerCount = fingerCount;
            this.dorsalSide = dorsalSide;
            this.handDetected = handedness != null;
        }

        public static HandResult empty() {
            return new HandResult(null, null, 0, false);
        }
    }

    public HandDetectionHelper(Context context) {
        try {
            BaseOptions baseOptions = BaseOptions.builder()
                    .setModelAssetPath("hand_landmarker.task")
                    .build();
            HandLandmarker.HandLandmarkerOptions options = HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.IMAGE)
                    .setNumHands(1)
                    .setMinHandDetectionConfidence(0.5f)
                    .setMinHandPresenceConfidence(0.5f)
                    .setMinTrackingConfidence(0.5f)
                    .build();
            handLandmarker = HandLandmarker.createFromOptions(context, options);
        } catch (Throwable e) {
            // MediaPipe can throw Error (not Exception) if model file is missing
            android.util.Log.e("HandDetection",
                    "Failed to init HandLandmarker — model file may be missing from assets/", e);
        }
    }

    /**
     * Detect hands in a Bitmap and return a HandResult.
     */
    public HandResult detect(Bitmap bitmap) {
        if (handLandmarker == null)
            return HandResult.empty();
        try {
            MPImage mpImage = new BitmapImageBuilder(bitmap).build();
            HandLandmarkerResult result = handLandmarker.detect(mpImage);

            if (result == null || result.landmarks().isEmpty() || result.handedness().isEmpty()) {
                return HandResult.empty();
            }

            // MediaPipe returns handedness as a Category list
            String handedness = "Right";
            if (!result.handedness().isEmpty() && !result.handedness().get(0).isEmpty()) {
                // MediaPipe label: "Left" / "Right" (note: may be mirrored for selfie cam)
                handedness = result.handedness().get(0).get(0).categoryName();
            }

            int fingers = minutiaeExtractor.countExtendedFingers(result);
            boolean dorsal = minutiaeExtractor.isDorsalSide(result, handedness);

            return new HandResult(result, handedness, fingers, dorsal);
        } catch (Exception e) {
            e.printStackTrace();
            return HandResult.empty();
        }
    }

    public MinutiaeExtractor getMinutiaeExtractor() {
        return minutiaeExtractor;
    }

    public void close() {
        if (handLandmarker != null)
            handLandmarker.close();
    }
}
