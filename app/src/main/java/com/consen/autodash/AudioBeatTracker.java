package com.consen.autodash;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.audiofx.Visualizer;
import android.os.SystemClock;

/**
 * Rastreador de ritmo y espectro de audio en tiempo real para las barras y onda de Spotify.
 * Usa android.media.audiofx.Visualizer sobre la mezcla del sistema (session 0) cuando
 * está autorizado y activo, con respaldo orgánico ligado al avance de la canción.
 */
public class AudioBeatTracker {

    public static final int NUM_BANDS = 28;
    private static final float[] smoothedBands = new float[NUM_BANDS];
    private static volatile float bassEnergy = 0.2f;

    private static Visualizer visualizer = null;
    private static byte[] fftBuffer = null;
    private static boolean visualizerReady = false;
    private static long lastVisualizerAttempt = 0;
    private static long lastRealSignalTime = 0;

    public static synchronized void start(Context ctx) {
        if (visualizerReady || ctx == null) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastVisualizerAttempt < 5000) return;
        lastVisualizerAttempt = now;

        try {
            if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            Visualizer v = new Visualizer(0);
            int[] range = Visualizer.getCaptureSizeRange();
            int captureSize = Math.min(256, range[1]);
            if (captureSize < range[0]) captureSize = range[0];
            v.setCaptureSize(captureSize);
            v.setEnabled(true);
            visualizer = v;
            fftBuffer = new byte[captureSize];
            visualizerReady = true;
        } catch (Throwable ignored) {
            releaseQuietly();
        }
    }

    private static void releaseQuietly() {
        visualizerReady = false;
        if (visualizer != null) {
            try { visualizer.setEnabled(false); } catch (Throwable ignored) {}
            try { visualizer.release(); } catch (Throwable ignored) {}
            visualizer = null;
        }
    }

    /**
     * Actualiza y devuelve las bandas espectrales normalizadas [0f..1f] para el frame actual.
     */
    public static float[] updateAndGetBands(Context ctx, boolean isPlaying) {
        boolean gotRealFft = false;

        if (isPlaying) {
            if (!visualizerReady && ctx != null) {
                start(ctx);
            }
            if (visualizerReady && visualizer != null && fftBuffer != null) {
                try {
                    int status = visualizer.getFft(fftBuffer);
                    if (status == Visualizer.SUCCESS) {
                        float maxEnergy = 0f;
                        int halfLen = fftBuffer.length / 2;
                        float bassAcc = 0f;
                        int bassCount = 0;

                        for (int b = 0; b < NUM_BANDS; b++) {
                            // Mapeo logarítmico aproximado de bins FFT hacia las 28 barras
                            int startBin = 1 + (int) Math.floor((Math.pow(1.13, b) - 1.0) * 1.4);
                            int endBin = 1 + (int) Math.floor((Math.pow(1.13, b + 1) - 1.0) * 1.4);
                            if (startBin >= halfLen) startBin = halfLen - 1;
                            if (endBin <= startBin) endBin = startBin + 1;
                            if (endBin > halfLen) endBin = halfLen;

                            float magSum = 0f;
                            int count = 0;
                            for (int k = startBin; k < endBin; k++) {
                                float re = fftBuffer[2 * k];
                                float im = (2 * k + 1 < fftBuffer.length) ? fftBuffer[2 * k + 1] : 0f;
                                magSum += (float) Math.hypot(re, im);
                                count++;
                            }
                            float avgMag = (count > 0) ? (magSum / count) : 0f;
                            // Normalización perceptiva
                            float norm = (float) Math.min(1.0, Math.log1p(avgMag * 0.45) / 3.8);
                            if (norm > maxEnergy) maxEnergy = norm;

                            if (b < 6) {
                                bassAcc += norm;
                                bassCount++;
                            }

                            // Ataque rápido, caída suave
                            float alpha = (norm > smoothedBands[b]) ? 0.55f : 0.20f;
                            smoothedBands[b] = smoothedBands[b] * (1f - alpha) + norm * alpha;
                        }

                        if (maxEnergy > 0.04f) {
                            gotRealFft = true;
                            lastRealSignalTime = SystemClock.elapsedRealtime();
                            float targetBass = (bassCount > 0) ? (bassAcc / bassCount) : 0.2f;
                            bassEnergy = bassEnergy * 0.65f + targetBass * 0.35f;
                        }
                    }
                } catch (Throwable ignored) {
                    releaseQuietly();
                }
            }
        }

        long now = SystemClock.elapsedRealtime();
        boolean recentReal = (now - lastRealSignalTime) < 400;

        if (!gotRealFft && !recentReal) {
            if (isPlaying) {
                // Respaldo rítmico orgánico anclado al reloj de la canción actual
                float songSec = DashboardState.getCurrentPositionMs() / 1000f;
                float beatPulse = (float) Math.pow(Math.abs(Math.sin(songSec * Math.PI * 2.1f)), 2.2);
                bassEnergy = bassEnergy * 0.7f + (0.28f + 0.55f * beatPulse) * 0.3f;

                for (int b = 0; b < NUM_BANDS; b++) {
                    float nx = (float) b / (NUM_BANDS - 1);
                    // Dos crestas principales estilo espectro musical (similar a la referencia)
                    float cluster1 = (float) Math.exp(-Math.pow((nx - 0.20f) / 0.14f, 2.0));
                    float cluster2 = (float) Math.exp(-Math.pow((nx - 0.68f) / 0.16f, 2.0));
                    float envelope = 0.22f + 0.78f * Math.max(cluster1, cluster2);

                    float osc1 = (float) Math.abs(Math.sin(songSec * 6.4f + b * 0.65f));
                    float osc2 = (float) Math.abs(Math.cos(songSec * 9.8f - b * 0.43f));
                    float target = Math.min(1f, envelope * (0.30f + 0.45f * osc1 + 0.25f * osc2) * (0.75f + 0.35f * beatPulse));
                    smoothedBands[b] = smoothedBands[b] * 0.65f + target * 0.35f;
                }
            } else {
                // Pausa: silueta sutil en reposo
                bassEnergy = bassEnergy * 0.85f + 0.08f * 0.15f;
                for (int b = 0; b < NUM_BANDS; b++) {
                    float nx = (float) b / (NUM_BANDS - 1);
                    float rest = 0.10f + 0.12f * (float) Math.sin(nx * Math.PI);
                    smoothedBands[b] = smoothedBands[b] * 0.85f + rest * 0.15f;
                }
            }
        }

        return smoothedBands;
    }

    public static float getBassEnergy() {
        return bassEnergy;
    }
}
