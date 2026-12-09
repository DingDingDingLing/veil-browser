package com.secbrowser.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * 液态背景：多色柔光团缓慢漂移，为上层玻璃面板提供"被折射"的底色。
 * 纯 Canvas 绘制，minSdk 21 可用，25fps 低频刷新以降低功耗。
 */
public class AmbientBackdropView extends View {

    private static final int[] BLOB_COLORS = {
        0x5C79B8FF, 0x4D35D6C4, 0x52A98CFF, 0x38FFB37A, 0x40FFFFFF
    };
    private static final float[] BLOB_X = {0.12f, 0.94f, 0.78f, 0.06f, 0.55f};
    private static final float[] BLOB_Y = {0.06f, 0.20f, 0.88f, 0.84f, 0.46f};
    private static final float[] BLOB_R = {0.62f, 0.55f, 0.66f, 0.52f, 0.44f};
    private static final float[] BLOB_SPEED = {0.9f, 1.3f, 0.7f, 1.1f, 0.55f};
    private static final float[] BLOB_PHASE = {0f, 1.7f, 3.1f, 4.4f, 5.6f};

    private final Paint mBasePaint = new Paint(Paint.DITHER_FLAG);
    private final Paint mBlobPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RadialGradient[] mShaders = new RadialGradient[BLOB_COLORS.length];
    private final float[] mRadii = new float[BLOB_COLORS.length];

    private float mPhase;
    private boolean mRunning;

    private final Runnable mTicker = new Runnable() {
        @Override
        public void run() {
            if (!mRunning) return;
            mPhase += 0.0022f;
            if (mPhase > 1000f) mPhase = 0f;
            invalidate();
            postDelayed(this, 40L);
        }
    };

    public AmbientBackdropView(Context context) {
        this(context, null);
    }

    public AmbientBackdropView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        mBasePaint.setShader(new LinearGradient(
            w * 0.2f, 0f, w * 0.8f, h,
            new int[]{0xFFF7FAFF, 0xFFF5F2FF, 0xFFEDFBF6},
            new float[]{0f, 0.5f, 1f},
            Shader.TileMode.CLAMP));

        float max = Math.max(w, h);
        float min = Math.min(w, h);
        for (int i = 0; i < BLOB_COLORS.length; i++) {
            float r = Math.max(BLOB_R[i] * max * 0.7f, min * 0.42f);
            mRadii[i] = r;
            int core = BLOB_COLORS[i];
            int mid = (core & 0x00FFFFFF) | 0x1C000000;
            mShaders[i] = new RadialGradient(
                0f, 0f, r,
                new int[]{core, mid, 0x00000000},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawRect(0f, 0f, w, h, mBasePaint);

        float t = mPhase;
        for (int i = 0; i < BLOB_COLORS.length; i++) {
            if (mShaders[i] == null) continue;
            float speed = BLOB_SPEED[i];
            float phase = BLOB_PHASE[i];
            float cx = (BLOB_X[i] + 0.055f * (float) Math.sin(t * speed + phase)) * w;
            float cy = (BLOB_Y[i] + 0.048f * (float) Math.cos(t * speed * 0.8f + phase * 1.3f)) * h;
            mBlobPaint.setShader(mShaders[i]);
            canvas.save();
            canvas.translate(cx, cy);
            canvas.drawCircle(0f, 0f, mRadii[i], mBlobPaint);
            canvas.restore();
        }
        mBlobPaint.setShader(null);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mRunning = true;
        removeCallbacks(mTicker);
        postDelayed(mTicker, 60L);
    }

    @Override
    protected void onDetachedFromWindow() {
        mRunning = false;
        removeCallbacks(mTicker);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == View.VISIBLE) {
            if (!mRunning) {
                mRunning = true;
                removeCallbacks(mTicker);
                postDelayed(mTicker, 60L);
            }
        } else {
            mRunning = false;
            removeCallbacks(mTicker);
        }
    }
}