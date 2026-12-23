// Copyright 2026 Courville Software
// SPDX-License-Identifier: Apache-2.0

package com.archos.mediacenter.video.player;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

/**
 * Paints the ambient mode glow in the bars above and below the video. Sits behind the video
 * surfaces and draws nothing until setFrame() is called.
 */
public class AmbientGlowView extends View {

    /** Height of the glow bitmaps; bilinear scaling smooths the steps between rows. */
    private static final int ROWS = 24;
    /** Share of the distance to the new colors covered at each sample. */
    private static final float SMOOTHING = 0.25f;

    private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Bitmap mTop = Bitmap.createBitmap(AmbientGlow.COLUMNS, ROWS, Bitmap.Config.ARGB_8888);
    private final Bitmap mBottom = Bitmap.createBitmap(AmbientGlow.COLUMNS, ROWS, Bitmap.Config.ARGB_8888);
    private final float[] mTopColors = new float[AmbientGlow.COLUMNS * 3];
    private final float[] mBottomColors = new float[AmbientGlow.COLUMNS * 3];
    private final float[] mSample = new float[AmbientGlow.COLUMNS * 3];
    private final int[] mRow = new int[AmbientGlow.COLUMNS];
    private final Rect mTopBar = new Rect();
    private final Rect mBottomBar = new Rect();
    private boolean mHasFrame;

    public AmbientGlowView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** Takes a new downscaled video frame; the bars are given in this view's coordinates. */
    void setFrame(int[] pixels, int width, int height, Rect topBar, Rect bottomBar,
                  int intensity, int blur) {
        mTopBar.set(topBar);
        mBottomBar.set(bottomBar);
        update(pixels, width, height, true, mTopColors, mTop, intensity, blur);
        update(pixels, width, height, false, mBottomColors, mBottom, intensity, blur);
        mHasFrame = true;
        invalidate();
    }

    void clear() {
        if (!mHasFrame) return;
        mHasFrame = false;
        invalidate();
    }

    private void update(int[] pixels, int width, int height, boolean top, float[] colors,
                        Bitmap bitmap, int intensity, int blur) {
        AmbientGlow.sampleEdge(pixels, width, height, top, mSample);
        AmbientGlow.blur(mSample, AmbientGlow.blurRadius(blur));
        AmbientGlow.blend(colors, mSample, mHasFrame ? SMOOTHING : 1f);
        for (int y = 0; y < ROWS; y++) {
            // The row next to the picture is the last one of the top bar, the first of the bottom.
            float distance = (top ? ROWS - 1 - y : y) / (float) (ROWS - 1);
            for (int x = 0; x < AmbientGlow.COLUMNS; x++) {
                mRow[x] = AmbientGlow.color(colors[x * 3], colors[x * 3 + 1], colors[x * 3 + 2],
                        distance, intensity);
            }
            bitmap.setPixels(mRow, 0, AmbientGlow.COLUMNS, 0, y, AmbientGlow.COLUMNS, 1);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!mHasFrame) return;
        if (!mTopBar.isEmpty()) canvas.drawBitmap(mTop, null, mTopBar, mPaint);
        if (!mBottomBar.isEmpty()) canvas.drawBitmap(mBottom, null, mBottomBar, mPaint);
    }
}
