// Copyright 2026 Courville Software
// SPDX-License-Identifier: Apache-2.0

package com.archos.mediacenter.video.player;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;

import androidx.annotation.RequiresApi;

/**
 * Drives ambient mode in the fullscreen player: copies the video surface at a low rate and
 * size, and hands it to AmbientGlowView while there are bars above and below the picture.
 *
 * Only the SurfaceView path is covered; with OpenGL (3D) effects the SurfaceView is hidden and
 * no glow is drawn. All methods must be called on the UI thread.
 */
public class AmbientGlowController {

    static final String KEY_ENABLED = "ambient_mode";
    static final String KEY_INTENSITY = "ambient_mode_intensity";
    static final String KEY_BLUR = "ambient_mode_blur";
    private static final int DEFAULT_INTENSITY = 40;
    private static final int DEFAULT_BLUR = 60;

    private static final int SAMPLE_WIDTH = 128;
    private static final int SAMPLE_HEIGHT = 72;
    private static final long SAMPLE_PERIOD_MS = 66;
    /** Bars thinner than this are left black. */
    private static final int MIN_BAR_PX = 8;
    private static final int MAX_FAILURES = 15;

    private final Activity mActivity;
    private final SurfaceView mSurfaceView;
    private final AmbientGlowView mGlowView;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final int[] mPixels = new int[SAMPLE_WIDTH * SAMPLE_HEIGHT];
    private final int[] mVideoPos = new int[2];
    private final int[] mGlowPos = new int[2];
    private final Rect mTopBar = new Rect();
    private final Rect mBottomBar = new Rect();
    private Bitmap mBitmap;
    private int mIntensity;
    private int mBlur;
    private int mFailures;
    // Bumped by stop(): drops the callbacks of copies requested before it.
    private int mGeneration;
    private boolean mRunning;

    private final Runnable mTick = () -> {
        // start() only posts this on Android 7+; repeated here for lint.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) sample();
    };

    public AmbientGlowController(Activity activity, View root) {
        mActivity = activity;
        mSurfaceView = root.findViewById(com.archos.mediacenter.video.R.id.surface_view);
        mGlowView = root.findViewById(com.archos.mediacenter.video.R.id.ambient_glow_view);
    }

    /** Reads the settings and starts sampling if ambient mode is on. */
    public void start(SharedPreferences preferences) {
        stop();
        // PixelCopy of a SurfaceView needs Android 7.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return;
        if (!preferences.getBoolean(KEY_ENABLED, false)) return;
        mIntensity = preferences.getInt(KEY_INTENSITY, DEFAULT_INTENSITY);
        mBlur = preferences.getInt(KEY_BLUR, DEFAULT_BLUR);
        mFailures = 0;
        mRunning = true;
        mHandler.post(mTick);
    }

    public void stop() {
        mRunning = false;
        mGeneration++;
        mHandler.removeCallbacks(mTick);
        mGlowView.clear();
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private void sample() {
        if (!mRunning) return;
        if (!findBars()) {
            mGlowView.clear();
            scheduleNext();
            return;
        }
        if (mBitmap == null) {
            mBitmap = Bitmap.createBitmap(SAMPLE_WIDTH, SAMPLE_HEIGHT, Bitmap.Config.ARGB_8888);
        }
        final int generation = mGeneration;
        try {
            PixelCopy.request(mSurfaceView, mBitmap, result -> {
                if (generation != mGeneration) return;
                if (result == PixelCopy.SUCCESS) {
                    mFailures = 0;
                    mBitmap.getPixels(mPixels, 0, SAMPLE_WIDTH, 0, 0, SAMPLE_WIDTH, SAMPLE_HEIGHT);
                    mGlowView.setFrame(mPixels, SAMPLE_WIDTH, SAMPLE_HEIGHT, mTopBar, mBottomBar,
                            mIntensity, mBlur);
                } else {
                    onCopyFailed();
                }
                scheduleNext();
            }, mHandler);
        } catch (IllegalArgumentException e) {
            // The surface went away between the validity check and the request.
            onCopyFailed();
            scheduleNext();
        }
    }

    private void scheduleNext() {
        // Protected or not yet started video cannot be copied: retry, but much less often.
        mHandler.postDelayed(mTick, mFailures < MAX_FAILURES ? SAMPLE_PERIOD_MS : 2000);
    }

    private void onCopyFailed() {
        if (mFailures < MAX_FAILURES && ++mFailures == MAX_FAILURES) mGlowView.clear();
    }

    /** Fills mTopBar and mBottomBar; false when there is nothing to draw. */
    @RequiresApi(Build.VERSION_CODES.N)
    private boolean findBars() {
        // Fullscreen only.
        if (mActivity.isInPictureInPictureMode() || mActivity.isInMultiWindowMode()) return false;
        if (!mSurfaceView.isShown() || !mSurfaceView.getHolder().getSurface().isValid()) return false;
        mSurfaceView.getLocationInWindow(mVideoPos);
        mGlowView.getLocationInWindow(mGlowPos);
        int left = mVideoPos[0] - mGlowPos[0];
        int top = mVideoPos[1] - mGlowPos[1];
        int right = left + mSurfaceView.getWidth();
        int bottom = top + mSurfaceView.getHeight();
        // Zoomed past the screen: keep the glow on the visible part of the picture.
        left = Math.max(0, left);
        right = Math.min(mGlowView.getWidth(), right);
        mTopBar.set(left, 0, right, top);
        mBottomBar.set(left, bottom, right, mGlowView.getHeight());
        if (mTopBar.height() < MIN_BAR_PX) mTopBar.setEmpty();
        if (mBottomBar.height() < MIN_BAR_PX) mBottomBar.setEmpty();
        return !mTopBar.isEmpty() || !mBottomBar.isEmpty();
    }
}
