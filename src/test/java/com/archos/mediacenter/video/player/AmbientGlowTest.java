// Copyright 2026 Courville Software
// SPDX-License-Identifier: Apache-2.0

package com.archos.mediacenter.video.player;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;

public class AmbientGlowTest {
    private static final int W = 128, H = 72;
    private final float[] mOut = new float[AmbientGlow.COLUMNS * 3];

    @Test
    public void eachEdgeTakesItsOwnColor() {
        int[] frame = new int[W * H];
        Arrays.fill(frame, 0, W * H / 2, 0xffff0000);
        Arrays.fill(frame, W * H / 2, W * H, 0xff0000ff);
        AmbientGlow.sampleEdge(frame, W, H, true, mOut);
        assertEquals(255, mOut[0], 0.01);
        assertEquals(0, mOut[2], 0.01);
        AmbientGlow.sampleEdge(frame, W, H, false, mOut);
        assertEquals(0, mOut[0], 0.01);
        assertEquals(255, mOut[2], 0.01);
    }

    @Test
    public void blurSpreadsColorAndKeepsFlatRowsUnchanged() {
        Arrays.fill(mOut, 100);
        AmbientGlow.blur(mOut, AmbientGlow.blurRadius(100));
        assertEquals(100, mOut[0], 0.01);
        Arrays.fill(mOut, 0);
        mOut[16 * 3] = 255;
        AmbientGlow.blur(mOut, 2);
        assertEquals(true, mOut[18 * 3] > 0);
        assertEquals(true, mOut[16 * 3] < 255);
    }

    @Test
    public void zeroBlurLeavesColorsAlone() {
        mOut[3] = 200;
        AmbientGlow.blur(mOut, AmbientGlow.blurRadius(0));
        assertEquals(200, mOut[3], 0);
    }

    @Test
    public void glowFadesTowardTheScreenEdge() {
        assertEquals(0x660a141e, AmbientGlow.color(10, 20, 30, 0, 40));
        assertEquals(0, AmbientGlow.color(10, 20, 30, 1, 40) >>> 24);
    }

    @Test
    public void blendMovesPartOfTheWay() {
        float[] current = {0}, target = {100};
        AmbientGlow.blend(current, target, 0.25f);
        assertEquals(25, current[0], 0.01);
    }
}
