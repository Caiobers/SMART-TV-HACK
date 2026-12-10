package com.lumen.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Linha de menu estilo Ajustes do tvOS: focada vira pílula branca com texto escuro. */
final class MenuRow extends LinearLayout {
    private final GradientDrawable bg;
    private final TextView title, value;
    private final ImageView trail;
    private Glyph glyph;
    private boolean checked;
    private float amt;
    private ValueAnimator va;

    MenuRow(Context c, String text) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setFocusable(true);
        setClickable(true);
        setDefaultFocusHighlightEnabled(false);
        setMinimumHeight(Ui.dp(54));
        setPadding(Ui.dp(20), Ui.dp(12), Ui.dp(16), Ui.dp(12));
        bg = Ui.round(0x00FFFFFF, 14);
        setBackground(bg);

        title = Ui.text(c, text, 17, Ui.WHITE, Ui.MED);
        addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        value = Ui.text(c, "", 16, Ui.TEXT3, Ui.REG);
        value.setVisibility(GONE);
        LayoutParams vp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        vp.setMarginStart(Ui.dp(12));
        addView(value, vp);

        trail = new ImageView(c);
        trail.setVisibility(GONE);
        LayoutParams tp = new LayoutParams(Ui.dp(18), Ui.dp(18));
        tp.setMarginStart(Ui.dp(10));
        addView(trail, tp);
    }

    MenuRow value(String v) {
        if (v == null || v.isEmpty()) {
            value.setVisibility(GONE);
        } else {
            value.setText(v);
            value.setVisibility(VISIBLE);
        }
        return this;
    }

    MenuRow chevron() {
        glyph = new Glyph(Glyph.CHEVRON, Ui.TEXT3);
        trail.setImageDrawable(glyph);
        trail.setVisibility(VISIBLE);
        apply(amt);
        return this;
    }

    MenuRow check(boolean on) {
        checked = on;
        if (glyph == null || glyph.type != Glyph.CHECK) {
            glyph = new Glyph(Glyph.CHECK, Ui.WHITE);
            trail.setImageDrawable(glyph);
        }
        trail.setVisibility(on ? VISIBLE : INVISIBLE);
        apply(amt);
        return this;
    }

    boolean isChecked() { return checked; }

    @Override
    protected void onFocusChanged(boolean f, int direction, Rect previous) {
        super.onFocusChanged(f, direction, previous);
        animate().scaleX(f ? 1.03f : 1f).scaleY(f ? 1.03f : 1f).translationZ(f ? Ui.dp(8) : 0f)
                .setDuration(220).setInterpolator(f ? Ui.SPRING : Ui.OUT).start();
        if (va != null) va.cancel();
        va = ValueAnimator.ofFloat(amt, f ? 1f : 0f);
        va.setDuration(200);
        va.setInterpolator(Ui.OUT);
        va.addUpdateListener(a -> apply((Float) a.getAnimatedValue()));
        va.start();
    }

    private void apply(float a) {
        amt = a;
        bg.setColor(Ui.lerp(0x00FFFFFF, 0xF2FFFFFF, a));
        title.setTextColor(Ui.lerp(Ui.WHITE, 0xFF000000, a));
        value.setTextColor(Ui.lerp(Ui.TEXT3, 0x99000000, a));
        if (glyph != null) {
            int base = glyph.type == Glyph.CHECK ? Ui.WHITE : Ui.TEXT3;
            glyph.setColor(Ui.lerp(base, 0xFF000000, a));
        }
    }
}
