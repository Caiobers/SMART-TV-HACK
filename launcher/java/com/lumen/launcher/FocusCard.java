package com.lumen.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

/**
 * Card de vidro estilo tvOS: ao receber foco amplia para 1.07x com curva de mola,
 * ganha sombra difusa (translationZ) e realce na borda de 1px.
 * OK longo ou tecla Menu disparam o long-click (menu de ações).
 */
class FocusCard extends FrameLayout {
    private static final int RING_N = 0x24FFFFFF, RING_F = 0x99FFFFFF;

    private final GradientDrawable fill, ring;
    private final float radius;
    private float amt;
    private ValueAnimator va;
    private int fillN = 0x1FFFFFFF, fillF = 0x38FFFFFF;
    float focusScale = 1.07f;

    FocusCard(Context c, float radiusDp) {
        super(c);
        radius = Ui.dp(radiusDp);
        setFocusable(true);
        setClickable(true);
        setDefaultFocusHighlightEnabled(false);
        fill = new GradientDrawable();
        fill.setCornerRadius(radius);
        ring = new GradientDrawable();
        ring.setCornerRadius(radius);
        ring.setColor(0x00000000);
        setBackground(fill);
        setForeground(ring);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
            }
        });
        setClipToOutline(true);
        if (Build.VERSION.SDK_INT >= 28) {
            setOutlineAmbientShadowColor(0xFF000000);
            setOutlineSpotShadowColor(0xFF000000);
        }
        setAmt(0f);
    }

    void setFill(int normal, int focused) {
        fillN = normal;
        fillF = focused;
        setAmt(amt);
    }

    private void setAmt(float a) {
        amt = a;
        fill.setColor(Ui.lerp(fillN, fillF, a));
        int w = Math.round(Ui.hairline() + a * (Ui.dp(1.5f) - Ui.hairline()));
        ring.setStroke(Math.max(1, w), Ui.lerp(RING_N, RING_F, a));
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        animate().scaleX(focused ? focusScale : 1f).scaleY(focused ? focusScale : 1f)
                .translationZ(focused ? Ui.dp(18) : 0f)
                .setDuration(Ui.DUR).setInterpolator(focused ? Ui.SPRING : Ui.OUT).start();
        if (va != null) va.cancel();
        va = ValueAnimator.ofFloat(amt, focused ? 1f : 0f);
        va.setDuration(Ui.DUR);
        va.setInterpolator(Ui.OUT);
        va.addUpdateListener(a -> setAmt((Float) a.getAnimatedValue()));
        va.start();
    }

    @Override
    public void setPressed(boolean pressed) {
        boolean was = isPressed();
        super.setPressed(pressed);
        if (pressed != was && isFocused()) {
            float s = pressed ? focusScale * 0.97f : focusScale;
            animate().scaleX(s).scaleY(s).setDuration(120).setInterpolator(Ui.OUT).start();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU && isLongClickable()) return true;
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU && isLongClickable()) {
            performLongClick();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }
}
