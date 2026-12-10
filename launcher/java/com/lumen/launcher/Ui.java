package com.lumen.launcher;

import android.animation.ArgbEvaluator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

/** Tokens visuais: tipografia, cores, curvas de animação e superfícies de vidro. */
final class Ui {
    private Ui() {}

    static float density = 2f;
    static Typeface REG, MED, SEMI, BOLD;

    /** Curva com leve overshoot (sensação de mola) para ganhar foco. */
    static final Interpolator SPRING = new PathInterpolator(0.25f, 0.9f, 0.3f, 1.06f);
    /** Ease-out suave para perder foco e transições. */
    static final Interpolator OUT = new PathInterpolator(0.16f, 1f, 0.3f, 1f);
    static final int DUR = 240;

    static final int WHITE = 0xFFFFFFFF;
    static final int TEXT2 = 0xB3FFFFFF;
    static final int TEXT3 = 0x80FFFFFF;

    private static final ArgbEvaluator ARGB = new ArgbEvaluator();

    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        if (REG != null) return;
        AssetManager am = c.getAssets();
        // Se você colocar os arquivos da Inter em launcher/assets/fonts, eles são usados; senão, sans-serif do sistema.
        REG = font(am, "Inter-Regular.ttf", "sans-serif", Typeface.NORMAL);
        MED = font(am, "Inter-Medium.ttf", "sans-serif-medium", Typeface.NORMAL);
        SEMI = font(am, "Inter-SemiBold.ttf", "sans-serif-medium", Typeface.NORMAL);
        BOLD = font(am, "Inter-Bold.ttf", "sans-serif", Typeface.BOLD);
    }

    private static Typeface font(AssetManager am, String file, String family, int style) {
        try {
            return Typeface.createFromAsset(am, "fonts/" + file);
        } catch (RuntimeException e) {
            return Typeface.create(family, style);
        }
    }

    static int dp(float v) { return Math.round(v * density); }

    static int hairline() { return Math.max(1, Math.round(density * 0.5f)); }

    static int lerp(int from, int to, float t) { return (Integer) ARGB.evaluate(t, from, to); }

    static TextView text(Context c, CharSequence s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        if (sp >= 18) t.setLetterSpacing(-0.015f);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    static GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    static GradientDrawable glass(int fill, int stroke, float radiusDp) {
        GradientDrawable g = round(fill, radiusDp);
        g.setStroke(hairline(), stroke);
        return g;
    }

    static void register(Context c, BroadcastReceiver r, IntentFilter f) {
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, f, Context.RECEIVER_EXPORTED);
        else c.registerReceiver(r, f);
    }
}
