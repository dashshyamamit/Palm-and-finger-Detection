package com.palmscan.app.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * In-memory singleton session — tracks handedness, palm file, finger records,
 * captured finger images, and luminosity log for the current scan session.
 * Equivalent to the NestJS SessionService.
 */
public class SessionManager {

    // ── Data classes ──────────────────────────────────────────────────────────

    public static class FingerRecord {
        public final String name;
        public final Map<String, Double> descriptor;

        public FingerRecord(String name, Map<String, Double> descriptor) {
            this.name = name;
            this.descriptor = descriptor;
        }
    }

    public static class LuminosityPoint {
        public final String timestamp;
        public final double brightnessScore;
        public final String lightType;
        public final double blurScore;
        public final String focusDistance;
        public final String cameraType;

        public LuminosityPoint(String timestamp, double brightnessScore,
                String lightType, double blurScore,
                String focusDistance, String cameraType) {
            this.timestamp = timestamp;
            this.brightnessScore = brightnessScore;
            this.lightType = lightType;
            this.blurScore = blurScore;
            this.focusDistance = focusDistance;
            this.cameraType = cameraType;
        }
    }

    public static class ValidationResult {
        public final boolean matched;
        public final String fingerName;
        public final double score;
        public final String error;

        public ValidationResult(boolean matched, String fingerName, double score, String error) {
            this.matched = matched;
            this.fingerName = fingerName;
            this.score = score;
            this.error = error;
        }
    }

    // ── Singleton ─────────────────────────────────────────────────────────────

    private static SessionManager instance;

    public static SessionManager getInstance() {
        if (instance == null)
            instance = new SessionManager();
        return instance;
    }

    // ── Session state ─────────────────────────────────────────────────────────

    private String handedness; // "Left" | "Right"
    private String palmFile;
    private List<FingerRecord> fingerRecords = new ArrayList<>();
    private List<String> capturedFingers = new ArrayList<>();
    private List<LuminosityPoint> luminosityLog = new ArrayList<>();

    private static final double MATCH_THRESHOLD = 0.5;

    public void reset() {
        handedness = null;
        palmFile = null;
        fingerRecords = new ArrayList<>();
        capturedFingers = new ArrayList<>();
        luminosityLog = new ArrayList<>();
    }

    public void setPalmData(String handedness, String palmFile, List<FingerRecord> records) {
        this.handedness = handedness;
        this.palmFile = palmFile;
        this.fingerRecords = new ArrayList<>(records);
    }

    public void addCapturedFinger(String filename) {
        capturedFingers.add(filename);
    }

    public void addLuminosityPoint(LuminosityPoint point) {
        luminosityLog.add(point);
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public String getHandedness() {
        return handedness;
    }

    public String getPalmFile() {
        return palmFile;
    }

    public List<FingerRecord> getFingerRecords() {
        return fingerRecords;
    }

    public List<String> getCapturedFingers() {
        return capturedFingers;
    }

    public List<LuminosityPoint> getLuminosityLog() {
        return luminosityLog;
    }

    public int getCapturedCount() {
        return capturedFingers.size();
    }

    // ── Validation (port of FingerService._scoreDescriptors) ─────────────────

    public ValidationResult validateFinger(String detectedHandedness,
            Map<String, Double> descriptor,
            String fingerName) {
        if (fingerRecords.isEmpty()) {
            return new ValidationResult(false, fingerName, 0,
                    "No palm minutiae on record — capture palm first");
        }

        // Cross-hand check
        if (handedness != null && !detectedHandedness.equals(handedness)) {
            return new ValidationResult(false, fingerName, 0,
                    "Incorrect Finger — hand does not match recorded palm.");
        }

        // Score each record
        double bestScore = -1;
        String bestName = fingerName;
        for (FingerRecord rec : fingerRecords) {
            double s = scoreDescriptors(rec.descriptor, descriptor);
            if (s > bestScore) {
                bestScore = s;
                bestName = rec.name;
            }
        }

        if (bestScore < MATCH_THRESHOLD) {
            return new ValidationResult(false, fingerName, bestScore, "Finger does not match.");
        }
        return new ValidationResult(true, bestName, bestScore, null);
    }

    private double scoreDescriptors(Map<String, Double> a, Map<String, Double> b) {
        int count = 0;
        double totalDiff = 0;
        for (Map.Entry<String, Double> entry : a.entrySet()) {
            if (b.containsKey(entry.getKey())) {
                totalDiff += Math.abs(entry.getValue() - b.get(entry.getKey()));
                count++;
            }
        }
        if (count == 0)
            return 0;
        double avgDiff = totalDiff / count;
        return Math.max(0, 1 - avgDiff * 2);
    }
}
