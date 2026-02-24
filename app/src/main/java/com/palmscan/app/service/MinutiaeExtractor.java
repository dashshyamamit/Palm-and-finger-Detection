package com.palmscan.app.service;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Extracts scale-invariant finger descriptors from MediaPipe HandLandmarker
 * results.
 * Descriptor: relative distances between finger-tip and base landmarks,
 * normalised
 * by hand size — equivalent to the web minutiae.js extractPalmRecord().
 *
 * Landmark indices (MediaPipe Hands):
 * 0=WRIST, 1-4=THUMB(CMC→TIP), 5-8=INDEX(MCP→TIP),
 * 9-12=MIDDLE, 13-16=RING, 17-20=PINKY
 */
public class MinutiaeExtractor {

    // Tip indices for each finger
    private static final int THUMB_TIP = 4;
    private static final int INDEX_TIP = 8;
    private static final int MIDDLE_TIP = 12;
    private static final int RING_TIP = 16;
    private static final int PINKY_TIP = 20;
    private static final int WRIST = 0;

    // MCP (base knuckle) of each finger
    private static final int[] FINGER_MCPS = { 2, 5, 9, 13, 17 };
    private static final int[] FINGER_TIPS = { THUMB_TIP, INDEX_TIP, MIDDLE_TIP, RING_TIP, PINKY_TIP };
    private static final String[] FINGER_NAMES = { "Thumb", "Index", "Middle", "Ring", "Little" };

    /**
     * Extract a descriptor map for each finger from a HandLandmarkerResult.
     * Returns null if no hands detected.
     */
    public Map<String, Double>[] extractDescriptors(HandLandmarkerResult result) {
        if (result == null || result.landmarks().isEmpty())
            return null;

        List<NormalizedLandmark> lms = result.landmarks().get(0); // first hand
        if (lms.size() < 21)
            return null;

        // Hand size = distance from wrist to middle-finger MCP (normaliser)
        double handSize = dist(lms.get(WRIST), lms.get(9));
        if (handSize < 1e-6)
            return null;

        @SuppressWarnings("unchecked")
        Map<String, Double>[] descriptors = new HashMap[5];

        for (int i = 0; i < 5; i++) {
            Map<String, Double> d = new HashMap<>();
            NormalizedLandmark tip = lms.get(FINGER_TIPS[i]);
            NormalizedLandmark mcp = lms.get(FINGER_MCPS[i]);
            NormalizedLandmark wrist = lms.get(WRIST);

            // tip-to-wrist distance (normalised)
            d.put("tipToWrist", dist(tip, wrist) / handSize);
            // tip-to-mcp distance (finger extension)
            d.put("tipToMcp", dist(tip, mcp) / handSize);
            // mcp-to-wrist (bone length proxy)
            d.put("mcpToWrist", dist(mcp, wrist) / handSize);
            // tip angle (relative x offset from wrist)
            d.put("tipDeltaX", (double) (tip.x() - wrist.x()) / handSize);
            d.put("tipDeltaY", (double) (tip.y() - wrist.y()) / handSize);

            descriptors[i] = d;
        }
        return descriptors;
    }

    /**
     * Build a FingerRecord list from a HandLandmarkerResult (for palm capture).
     */
    public List<SessionManager.FingerRecord> buildFingerRecords(HandLandmarkerResult result) {
        Map<String, Double>[] descs = extractDescriptors(result);
        if (descs == null)
            return null;

        List<SessionManager.FingerRecord> list = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            list.add(new SessionManager.FingerRecord(FINGER_NAMES[i], descs[i]));
        }
        return list;
    }

    /**
     * Detect dorsal side: if the thumb is on the wrong side for the given
     * handedness,
     * the user is showing the back of the hand.
     */
    public boolean isDorsalSide(HandLandmarkerResult result, String handedness) {
        if (result == null || result.landmarks().isEmpty())
            return false;
        List<NormalizedLandmark> lms = result.landmarks().get(0);
        if (lms.size() < 21)
            return false;

        NormalizedLandmark thumb = lms.get(THUMB_TIP);
        NormalizedLandmark pinky = lms.get(PINKY_TIP);

        // For right hand palm-up: thumb is to the LEFT; dorsal = thumb is RIGHT
        boolean thumbIsRight = thumb.x() > pinky.x();
        if ("Right".equals(handedness))
            return thumbIsRight;
        return !thumbIsRight;
    }

    /**
     * Count extended fingers (tip is above MCP in Y — assuming camera above).
     */
    public int countExtendedFingers(HandLandmarkerResult result) {
        if (result == null || result.landmarks().isEmpty())
            return 0;
        List<NormalizedLandmark> lms = result.landmarks().get(0);
        int count = 0;
        for (int i = 0; i < 5; i++) {
            NormalizedLandmark tip = lms.get(FINGER_TIPS[i]);
            NormalizedLandmark mcp = lms.get(FINGER_MCPS[i]);
            // "above" in image coords means smaller y
            if (tip.y() < mcp.y())
                count++;
        }
        return count;
    }

    private double dist(NormalizedLandmark a, NormalizedLandmark b) {
        double dx = a.x() - b.x();
        double dy = a.y() - b.y();
        return Math.sqrt(dx * dx + dy * dy);
    }
}
