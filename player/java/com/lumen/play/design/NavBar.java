package com.lumen.play.design;

import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Barra de abas flutuante (tvOS): pílula de vidro centralizada com as abas e o relógio à direita.
 * A aba ativa tem vidro claro; a aba em foco vira branca com texto escuro.
 * Trocar o foco de aba troca a tela (como no Apple TV), com um pequeno atraso para não piscar.
 */
public final class NavBar extends FrameLayout {
    public interface Listener { void onTab(int index); }

    public static final String[] TABS = {"Busca", "Início", "Minha Lista", "Filmes", "Séries", "TV ao Vivo", "Ajustes"};
    public static final int SEARCH = 0, HOME = 1, MYLIST = 2, MOVIES = 3, SERIES = 4, LIVE = 5, SETTINGS = 6;

    private final Tab[] tabs = new Tab[TABS.length];
    private final TextView clock;
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", new Locale("pt", "BR"));
    private int selected = HOME;
    private Listener listener;
    private final Runnable commit = () -> { if (listener != null) listener.onTab(selected); };
    private boolean hidden;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) { updateClock(); }
    };

    public NavBar(Context c) {
        super(c);
        setClipChildren(false);
        setClipToPadding(false);
        setPadding(Theme.dp(Theme.EDGE), Theme.dp(26), Theme.dp(Theme.EDGE), 0);

        LinearLayout pill = new LinearLayout(c);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(Theme.dp(6), Theme.dp(6), Theme.dp(6), Theme.dp(6));
        pill.setBackground(Theme.glass(0x8C16161B, 0x24FFFFFF, Theme.R_PILL));
        pill.setClipChildren(false);
        pill.setClipToPadding(false);
        pill.setElevation(Theme.dp(8));
        for (int i = 0; i < TABS.length; i++) {
            Tab t = new Tab(c, i);
            tabs[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.leftMargin = Theme.dp(2);
            pill.addView(t, lp);
        }
        addView(pill, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP));

        clock = Theme.text(c, "", Theme.T_HEADLINE, Theme.TEXT, Theme.SEMI);
        clock.setPadding(Theme.dp(16), Theme.dp(11), Theme.dp(16), Theme.dp(11));
        clock.setBackground(Theme.glass(0x8C16161B, 0x24FFFFFF, Theme.R_PILL));
        addView(clock, new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.TOP));
        updateClock();
        tabs[HOME].setSelectedTab(true);
    }

    public void setListener(Listener l) { listener = l; }

    public View tab(int i) { return tabs[i]; }

    public int selected() { return selected; }

    /** Seleciona a aba sem passar pelo foco (ex.: Voltar leva ao Início). */
    public void select(int i, boolean notify) {
        if (i == selected) return;
        tabs[selected].setSelectedTab(false);
        selected = i;
        tabs[i].setSelectedTab(true);
        removeCallbacks(commit);
        if (notify) commit.run();
    }

    /** Esconde a barra ao rolar para o conteúdo (tvOS) e mostra de volta no topo. */
    public void setHidden(boolean h) {
        if (h == hidden) return;
        hidden = h;
        animate().translationY(h ? -Theme.dp(90) : 0).alpha(h ? 0f : 1f)
                .setDuration(Theme.DUR + 80).setInterpolator(Theme.OUT).start();
        for (Tab t : tabs) t.setFocusable(!h);
    }

    private void updateClock() { clock.setText(fmt.format(new Date())); }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) getContext().registerReceiver(tick, f, 2 /* RECEIVER_EXPORTED */);
        else getContext().registerReceiver(tick, f);
        updateClock();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        try {
            getContext().unregisterReceiver(tick);
        } catch (IllegalArgumentException ignored) {
            // já removido
        }
    }

    /** Lupa desenhada à mão (sem ícones/fontes extras no APK). */
    private static final class Lens extends android.graphics.drawable.Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Lens() {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Theme.dp(1.9f));
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        void setColor(int c) {
            p.setColor(c);
            invalidateSelf();
        }

        @Override
        public void draw(Canvas cv) {
            Rect b = getBounds();
            float s = b.width(), r = s * 0.33f, cx = b.left + s * 0.42f, cy = b.top + s * 0.42f;
            cv.drawCircle(cx, cy, r, p);
            cv.drawLine(cx + r * 0.75f, cy + r * 0.75f, b.left + s * 0.92f, b.top + s * 0.92f, p);
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private final class Tab extends TextView {
        private final int index;
        private final GradientDrawable bg = Theme.round(0x00FFFFFF, Theme.R_PILL);
        private float amt;
        private boolean sel;
        private ValueAnimator va;
        private final Lens lens;

        Tab(Context c, int index) {
            super(c);
            this.index = index;
            setText(TABS[index]);
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Theme.T_BODY);
            setTypeface(Theme.SEMI);
            setIncludeFontPadding(false);
            setSingleLine(true);
            setGravity(Gravity.CENTER);
            setPadding(Theme.dp(18), Theme.dp(10), Theme.dp(18), Theme.dp(10));
            setFocusable(true);
            setClickable(true);
            setDefaultFocusHighlightEnabled(false);
            setBackground(bg);
            if (index == SEARCH) {
                lens = new Lens();
                lens.setBounds(0, 0, Theme.dp(15), Theme.dp(15));
                setCompoundDrawablesRelative(lens, null, null, null);
                setCompoundDrawablePadding(Theme.dp(8));
            } else {
                lens = null;
            }
            apply();
            setOnClickListener(v -> {
                NavBar.this.removeCallbacks(commit);
                select(index, false);
                commit.run();
            });
        }

        void setSelectedTab(boolean s) {
            sel = s;
            apply();
        }

        private void apply() {
            int base = sel ? 0x2EFFFFFF : 0x00FFFFFF;
            bg.setColor(Theme.lerp(base, 0xFFFFFFFF, amt));
            setTextColor(Theme.lerp(sel ? Theme.TEXT : Theme.TEXT2, Theme.ON_LIGHT, amt));
            if (lens != null) lens.setColor(getCurrentTextColor());
            invalidate();
        }

        @Override
        protected void onFocusChanged(boolean focused, int direction, Rect previous) {
            super.onFocusChanged(focused, direction, previous);
            animate().scaleX(focused ? 1.06f : 1f).scaleY(focused ? 1.06f : 1f)
                    .setDuration(Theme.DUR).setInterpolator(focused ? Theme.SPRING : Theme.OUT).start();
            if (va != null) va.cancel();
            va = ValueAnimator.ofFloat(amt, focused ? 1f : 0f);
            va.setDuration(Theme.DUR_FAST + 40);
            va.setInterpolator(Theme.OUT);
            va.addUpdateListener(an -> {
                amt = (Float) an.getAnimatedValue();
                apply();
            });
            va.start();
            if (focused && index != selected) {
                select(index, false);
                NavBar.this.removeCallbacks(commit);
                NavBar.this.postDelayed(commit, 260);
            }
        }
    }
}
