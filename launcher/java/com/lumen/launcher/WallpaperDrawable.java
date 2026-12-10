package com.lumen.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Papéis de parede abstratos gerados por gradientes (independentes de resolução e sem peso no APK),
 * ou uma imagem do usuário em center-crop. Sempre com vinheta + escurecimento inferior para legibilidade.
 */
final class WallpaperDrawable extends Drawable {
    static final String[] NAMES = {"Grafite", "Aurora", "Crepúsculo", "Oceano", "Meia-noite"};
    static final int COUNT = NAMES.length;

    private static final int[] BASE = {0xFF0A0B0F, 0xFF04070D, 0xFF0C0709, 0xFF02060B, 0xFF000000};

    /** Manchas de luz: {x, y, raio} em frações da tela (raio relativo ao maior lado). */
    private static final float[][][] BLOBS = {
        {{0.18f, 0.12f, 0.75f}, {0.88f, 0.95f, 0.80f}, {0.60f, 0.50f, 0.50f}},
        {{0.12f, 0.90f, 0.80f}, {0.82f, 0.15f, 0.75f}, {0.55f, 0.62f, 0.55f}},
        {{0.85f, 0.90f, 0.85f}, {0.15f, 0.15f, 0.70f}, {0.98f, 0.05f, 0.40f}},
        {{0.70f, 0.25f, 0.85f}, {0.08f, 0.95f, 0.70f}, {0.40f, 0.60f, 0.40f}},
        {{0.50f, -0.10f, 1.00f}, {0.50f, 1.20f, 0.80f}},
    };
    private static final int[][] COLORS = {
        {0xFF263049, 0xFF1B2130, 0x6633394D},
        {0xFF0B4A55, 0xFF35205A, 0xAA102C66},
        {0xFF5A1D2D, 0xFF2A1740, 0xAA6B3A1E},
        {0xFF0A3557, 0xFF06303D, 0x6610406A},
        {0xFF16171C, 0x660D0E12},
    };

    private final int idx;
    private final Bitmap bmp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private Shader[] blobs = new Shader[0];
    private Shader vignette, bottom;

    WallpaperDrawable(int idx, Bitmap bmp) {
        this.idx = Math.max(0, Math.min(COUNT - 1, idx));
        this.bmp = bmp;
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        float big = Math.max(w, h);
        if (bmp == null) {
            float[][] bl = BLOBS[idx];
            int[] cl = COLORS[idx];
            blobs = new Shader[bl.length];
            for (int i = 0; i < bl.length; i++) {
                int col = cl[i];
                int mid = (col & 0x00FFFFFF) | ((Color.alpha(col) * 45 / 100) << 24);
                int clear = col & 0x00FFFFFF;
                blobs[i] = new RadialGradient(b.left + bl[i][0] * w, b.top + bl[i][1] * h, bl[i][2] * big,
                        new int[]{col, mid, clear}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            }
        } else {
            float s = Math.max(w / bmp.getWidth(), h / bmp.getHeight());
            matrix.reset();
            matrix.setScale(s, s);
            matrix.postTranslate(b.left + (w - bmp.getWidth() * s) / 2f, b.top + (h - bmp.getHeight() * s) / 2f);
        }
        vignette = new RadialGradient(b.exactCenterX(), b.top + h * 0.42f, (float) Math.hypot(w, h) * 0.62f,
                new int[]{0x00000000, 0x00000000, 0x99000000}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        bottom = new LinearGradient(0, b.top + h * 0.40f, 0, b.bottom, 0x00000000, 0x8C000000, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        paint.setShader(null);
        if (bmp != null) {
            c.drawBitmap(bmp, matrix, paint);
            c.drawColor(0x33000000);
        } else {
            c.drawColor(BASE[idx]);
            for (Shader s : blobs) {
                paint.setShader(s);
                c.drawRect(b, paint);
            }
        }
        if (vignette != null) {
            paint.setShader(vignette);
            c.drawRect(b, paint);
            paint.setShader(bottom);
            c.drawRect(b, paint);
        }
        paint.setShader(null);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }

    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }

    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
