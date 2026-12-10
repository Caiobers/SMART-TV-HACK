package com.lumen.play.design;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.View;

/** Círculo com a inicial da pessoa (estilo tvOS). Em foco: amplia com mola e ganha anel branco. */
public final class Avatar extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String initial;
    private final int color;
    private final boolean focusableAvatar;
    private float focusAmt;

    public Avatar(Context c, String name, int color, boolean focusable) {
        super(c);
        this.initial = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        this.color = color;
        this.focusableAvatar = focusable;
        letter.setColor(0xFFFFFFFF);
        letter.setTypeface(Theme.BOLD);
        letter.setTextAlign(Paint.Align.CENTER);
        ring.setStyle(Paint.Style.STROKE);
        setFocusable(focusable);
        setClickable(focusable);
        setDefaultFocusHighlightEnabled(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        int light = Theme.lerp(color, 0xFFFFFFFF, 0.28f), dark = Theme.lerp(color, 0xFF000000, 0.35f);
        fill.setShader(new LinearGradient(0, 0, w, h, light, dark, Shader.TileMode.CLAMP));
        letter.setTextSize(h * 0.44f);
        ring.setStrokeWidth(Math.max(2f, w * 0.035f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f;
        c.drawCircle(w / 2, h / 2, r, fill);
        Paint.FontMetrics fm = letter.getFontMetrics();
        c.drawText(initial, w / 2, h / 2 - (fm.ascent + fm.descent) / 2, letter);
        if (focusAmt > 0) {
            ring.setColor(Theme.lerp(0x00FFFFFF, 0xFFFFFFFF, focusAmt));
            c.drawCircle(w / 2, h / 2, r - ring.getStrokeWidth() / 2, ring);
        }
    }

    @Override
    protected void onFocusChanged(boolean f, int dir, Rect prev) {
        super.onFocusChanged(f, dir, prev);
        if (!focusableAvatar) return;
        focusAmt = f ? 1f : 0f;
        invalidate();
        float s = f ? 1.12f : 1f;
        animate().scaleX(s).scaleY(s).translationZ(f ? Theme.dp(16) : 0).setDuration(Theme.DUR)
                .setInterpolator(f ? Theme.SPRING : Theme.OUT).start();
    }
}
