// Copyright 2026 Courville Software
// SPDX-License-Identifier: Apache-2.0

package com.archos.mediacenter.video.player;

/**
 * Color math for the ambient mode glow: reduces the top or bottom edge of a downscaled video
 * frame to a row of soft colors. Plain Java, so it can be unit tested on the host.
 */
final class AmbientGlow {

    /** Number of color cells across the width of a bar. */
    static final int COLUMNS = 32;
    /** Part of the frame height, from each edge, that feeds the glow. */
    private static final float EDGE_FRACTION = 0.12f;
    private static final int MAX_BLUR_RADIUS = 8;

    private AmbientGlow() {}

    /**
     * Averages the edge band of a frame into COLUMNS colors.
     *
     * @param pixels ARGB frame, row by row, width * height long, width >= COLUMNS
     * @param top    true for the top edge, false for the bottom one
     * @param out    COLUMNS * 3 floats, filled with r, g, b in 0..255
     */
    static void sampleEdge(int[] pixels, int width, int height, boolean top, float[] out) {
        int rows = Math.max(1, Math.round(height * EDGE_FRACTION));
        int firstRow = top ? 0 : height - rows;
        for (int col = 0; col < COLUMNS; col++) {
            int left = col * width / COLUMNS;
            int right = (col + 1) * width / COLUMNS;
            long r = 0, g = 0, b = 0;
            for (int y = firstRow; y < firstRow + rows; y++) {
                for (int x = left; x < right; x++) {
                    int p = pixels[y * width + x];
                    r += (p >> 16) & 0xff;
                    g += (p >> 8) & 0xff;
                    b += p & 0xff;
                }
            }
            float count = (float) rows * (right - left);
            out[col * 3] = r / count;
            out[col * 3 + 1] = g / count;
            out[col * 3 + 2] = b / count;
        }
    }

    /** Horizontal blur radius in cells for a blur setting of 0..100. */
    static int blurRadius(int blurPercent) {
        return Math.round(clampPercent(blurPercent) * MAX_BLUR_RADIUS / 100f);
    }

    /** Box blur of a color row, run twice for a smoother result. Edge cells are repeated. */
    static void blur(float[] colors, int radius) {
        if (radius <= 0) return;
        float[] source = new float[colors.length];
        for (int pass = 0; pass < 2; pass++) {
            System.arraycopy(colors, 0, source, 0, colors.length);
            for (int col = 0; col < COLUMNS; col++) {
                for (int c = 0; c < 3; c++) {
                    float sum = 0;
                    for (int d = -radius; d <= radius; d++) {
                        int i = Math.max(0, Math.min(COLUMNS - 1, col + d));
                        sum += source[i * 3 + c];
                    }
                    colors[col * 3 + c] = sum / (2 * radius + 1);
                }
            }
        }
    }

    /** Moves current toward target, so that scene cuts fade instead of flashing. */
    static void blend(float[] current, float[] target, float amount) {
        for (int i = 0; i < current.length; i++) {
            current[i] += (target[i] - current[i]) * amount;
        }
    }

    /**
     * Color of one glow pixel.
     *
     * @param distance 0 next to the picture, 1 at the screen edge
     */
    static int color(float r, float g, float b, float distance, int intensityPercent) {
        float fade = 1f - Math.max(0f, Math.min(1f, distance));
        int alpha = Math.round(255 * clampPercent(intensityPercent) / 100f * fade * fade);
        return alpha << 24 | Math.round(r) << 16 | Math.round(g) << 8 | Math.round(b);
    }

    private static int clampPercent(int percent) {
        return Math.max(0, Math.min(100, percent));
    }
}
