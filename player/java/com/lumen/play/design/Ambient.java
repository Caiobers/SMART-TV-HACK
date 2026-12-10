package com.lumen.play.design;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Fundo com iluminação ambiente: preto-carvão + dois brilhos difusos tingidos pela cor dominante
 * da arte em destaque. A cor muda com transição suave quando o destaque muda.
 * (A TV é Android 11: sem blur em tempo real, então a "luz" é desenhada com gradientes radiais.)
 */
public final class Ambient extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color = 0xFF3D5AFE;
    private ValueAnimator va;

    public void setColor(int target, boolean animate) {
        if (va != null) va.cancel();
        if (!animate) {
            color = target;
            invalidateSelf();
            return;
        }
        final int from = color;
        va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(900);
        va.setInterpolator(Theme.OUT);
        va.addUpdateListener(a -> {
            color = Theme.lerp(from, target, (Float) a.getAnimatedValue());
            invalidateSelf();
        });
        va.start();
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float w = b.width(), h = b.height();
        p.setShader(null);
        p.setColor(Theme.BG);
        c.drawRect(b, p);
        int rgb = color & 0xFFFFFF;
        p.setShader(new RadialGradient(w * 0.18f, h * 1.05f, w * 0.75f, 0x38000000 | rgb, rgb, Shader.TileMode.CLAMP));
        c.drawRect(b, p);
        p.setShader(new RadialGradient(w * 0.92f, h * 0.05f, w * 0.6f, 0x24000000 | rgb, rgb, Shader.TileMode.CLAMP));
        c.drawRect(b, p);
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
