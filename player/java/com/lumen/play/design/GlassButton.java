package com.lumen.play.design;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

/**
 * Botão em pílula de vidro (tvOS): translúcido em repouso; em foco vira branco sólido
 * com texto escuro, amplia com mola e ganha sombra.
 */
public class GlassButton extends TextView {
    private final GradientDrawable bg;
    private ValueAnimator va;
    private float amt;

    public GlassButton(Context c, CharSequence label) {
        super(c);
        setText(label);
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Theme.T_HEADLINE);
        setTypeface(Theme.SEMI);
        setIncludeFontPadding(false);
        setSingleLine(true);
        setGravity(Gravity.CENTER);
        setPadding(Theme.dp(26), Theme.dp(13), Theme.dp(26), Theme.dp(13));
        setFocusable(true);
        setClickable(true);
        setDefaultFocusHighlightEnabled(false);
        bg = Theme.glass(Theme.GLASS, Theme.RIM, Theme.R_PILL);
        setBackground(bg);
        setAmt(0);
    }

    private void setAmt(float a) {
        amt = a;
        bg.setColor(Theme.lerp(0x40FFFFFF, 0xFFFFFFFF, a));
        bg.setStroke(Theme.hairline(), Theme.lerp(0x2EFFFFFF, 0xFFFFFFFF, a));
        setTextColor(Theme.lerp(Theme.TEXT, Theme.ON_LIGHT, a));
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        float s = focused ? Theme.SCALE_CARD + 0.01f : 1f;
        animate().scaleX(s).scaleY(s).translationZ(focused ? Theme.dp(12) : 0)
                .setDuration(Theme.DUR).setInterpolator(focused ? Theme.SPRING : Theme.OUT).start();
        if (va != null) va.cancel();
        va = ValueAnimator.ofFloat(amt, focused ? 1f : 0f);
        va.setDuration(Theme.DUR_FAST + 40);
        va.setInterpolator(Theme.OUT);
        va.addUpdateListener(an -> setAmt((Float) an.getAnimatedValue()));
        va.start();
    }

    @Override
    public void setPressed(boolean pressed) {
        boolean was = isPressed();
        super.setPressed(pressed);
        if (pressed != was && isFocused()) {
            float s = pressed ? Theme.SCALE_PRESS : Theme.SCALE_CARD + 0.01f;
            animate().scaleX(s).scaleY(s).setDuration(Theme.DUR_FAST).setInterpolator(Theme.OUT).start();
        }
    }
}
