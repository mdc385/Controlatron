package com.mouha.switchpad;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * First-open splash: a pixel mosaic fades in around the Controlatron wordmark,
 * then the whole layer dissolves into the app. Pure canvas, no library.
 */
class SplashView extends View {

    private final int bgColor;
    private final int bgColor2;
    private final int accent;
    private final boolean arabic;
    private android.graphics.Typeface arabicFace;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG
            | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF cell = new RectF();
    private final float[] threshold = new float[24 * 14];
    private final float[] hue = new float[24 * 14];
    private float progress = 0f;   // 0..1 mosaic + text in
    private float fade = 1f;       // 1 visible, 0 gone
    private Runnable done;

    SplashView(Context context, int bgColor, int bgColor2, int accent,
               boolean arabic, int seed) {
        super(context);
        this.bgColor = bgColor;
        this.bgColor2 = bgColor2;
        this.accent = accent;
        this.arabic = arabic;
        if (arabic) {
            try {
                arabicFace = Typeface.createFromAsset(context.getAssets(),
                        "ArefRuqaa-Bold.ttf");
            } catch (Throwable ignored) { }
        }
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        java.util.Random r = new java.util.Random(seed);
        for (int i = 0; i < threshold.length; i++) {
            threshold[i] = r.nextFloat() * 0.75f;
            hue[i] = 0.55f + r.nextFloat() * 0.45f;
        }
    }

    void play(Runnable after) {
        done = after;
        android.animation.ValueAnimator in = android.animation.ValueAnimator.ofFloat(0f, 1f);
        in.setDuration(760);
        in.setInterpolator(new android.view.animation.DecelerateInterpolator());
        in.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator a) {
                progress = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        in.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                postDelayed(out, 1165); // total 2.385 s
            }
        });
        in.start();
    }

    private final Runnable out = new Runnable() {
        @Override public void run() {
            android.animation.ValueAnimator v =
                    android.animation.ValueAnimator.ofFloat(1f, 0f);
            v.setDuration(460);
            v.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(android.animation.ValueAnimator a) {
                    fade = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            v.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) {
                    Runnable r = done;
                    done = null;
                    if (r != null) r.run();
                }
            });
            v.start();
        }
    };

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        int alpha = Math.round(255 * fade);
        android.graphics.LinearGradient deck = new android.graphics.LinearGradient(
                0f, 0f, 0f, h,
                Color.argb(alpha, Color.red(bgColor), Color.green(bgColor), Color.blue(bgColor)),
                Color.argb(alpha, Color.red(bgColor2), Color.green(bgColor2), Color.blue(bgColor2)),
                Shader.TileMode.CLAMP);
        paint.setShader(deck);
        paint.setStyle(Paint.Style.FILL);
        c.drawRect(0f, 0f, w, h, paint);
        paint.setShader(null);

        int cols = 24, rows = 14;
        float cw = w / cols, ch = h / rows;
        paint.setStyle(Paint.Style.FILL);
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                int i = y * cols + x;
                float local = (progress - threshold[i] * 0.55f) / 0.45f;
                if (local <= 0f) continue;
                if (local > 1f) local = 1f;
                float dist = (float) Math.hypot((x + 0.5f) / cols - 0.5f,
                        (y + 0.5f) / rows - 0.5f);
                float a = (1f - Math.min(1f, dist * 2.1f)) * 0.30f * local;
                int col = blend(accent, bgColor, hue[i] * 0.55f);
                paint.setColor(Color.argb(Math.round(a * 255 * fade),
                        Color.red(col), Color.green(col), Color.blue(col)));
                float gap = Math.min(cw, ch) * 0.16f;
                cell.set(x * cw + gap, y * ch + gap, (x + 1) * cw - gap,
                        (y + 1) * ch - gap);
                c.drawRoundRect(cell, gap, gap, paint);
            }
        }

        RadialGradient glow = new RadialGradient(w * 0.5f, h * 0.46f, Math.min(w, h) * 0.70f,
                blend(bgColor, accent, 0.22f), 0x00000000, Shader.TileMode.CLAMP);
        paint.setShader(glow);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float fadeIn = Math.max(0f, Math.min(1f, (progress - 0.30f) / 0.55f));
        text.setTextAlign(Paint.Align.CENTER);

        /* The wordmark is always Latin: it is the product name, not copy. */
        float base = Math.min(w, h);
        text.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        text.setTextSize(base * 0.150f);
        text.setLetterSpacing(-0.02f);
        text.setColor(withAlpha(0xFFFFFFFF, fadeIn * fade));
        c.drawText("Controlatron", w * 0.5f, h * 0.47f, text);

        paint.setColor(withAlpha(accent, fadeIn * fade));
        float barW = Math.min(w * 0.30f, h * 0.55f);
        cell.set(w * 0.5f - barW / 2f, h * 0.525f, w * 0.5f + barW / 2f,
                h * 0.525f + Math.max(2f, h * 0.006f));
        c.drawRoundRect(cell, h * 0.006f, h * 0.006f, paint);

        float lineFade = Math.max(0f, (progress - 0.55f) / 0.45f) * fade;
        if (arabic) {
            /* The Arabic line uses the supplied brush face; the name above
               stays in its own Latin wordmark. */
            text.setTypeface(arabicFace != null ? arabicFace
                    : Typeface.create("sans-serif-medium", Typeface.NORMAL));
            text.setTextSize(base * (arabicFace != null ? 0.085f : 0.042f));
            text.setLetterSpacing(0f);
            text.setColor(withAlpha(blend(accent, 0xFFFFFFFF, 0.80f), lineFade));
            c.drawText("بواسطة زوفنتيك", w * 0.5f, h * 0.635f, text);
        } else {
            text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            text.setTextSize(base * 0.038f);
            text.setLetterSpacing(0.14f);
            text.setColor(withAlpha(blend(accent, 0xFFFFFFFF, 0.55f), lineFade));
            c.drawText("POWERED BY XOVENTIC", w * 0.5f, h * 0.640f, text);
        }
    }

    private static int withAlpha(int color, float a) {
        if (a < 0f) a = 0f;
        if (a > 1f) a = 1f;
        return (color & 0x00FFFFFF) | (Math.round(a * 255) << 24);
    }

    private static int blend(int a, int b, float r) {
        return Color.rgb(
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * r),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * r),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * r));
    }
}
