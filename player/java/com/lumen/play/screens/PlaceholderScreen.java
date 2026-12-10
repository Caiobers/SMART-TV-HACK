package com.lumen.play.screens;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.lumen.play.design.GlassButton;
import com.lumen.play.design.Theme;

/** Abas que chegam nas próximas etapas: painel de vidro explicando o que vem. */
public final class PlaceholderScreen implements Screen {
    private final FrameLayout root;
    private final GlassButton btn;

    public PlaceholderScreen(Context c, Host host, String title, String body) {
        root = new FrameLayout(c);
        root.setClipChildren(false);
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(Theme.dp(48), Theme.dp(40), Theme.dp(48), Theme.dp(40));
        panel.setBackground(Theme.glass(0x8C16161B, Theme.RIM, Theme.R_PANEL));
        panel.setElevation(Theme.dp(10));

        panel.setClipChildren(false);
        panel.setClipToPadding(false);
        TextView eb = Theme.eyebrow(c, "Próxima etapa");
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, -2);
        el.gravity = Gravity.CENTER_HORIZONTAL;
        panel.addView(eb, el);
        TextView t = Theme.text(c, title, Theme.T_LARGE, Theme.TEXT, Theme.BOLD);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Theme.dp(12);
        panel.addView(t, tl);
        TextView b = Theme.text(c, body, Theme.T_BODY, Theme.TEXT2, Theme.REG);
        b.setSingleLine(false);
        b.setMaxLines(4);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setLineSpacing(Theme.dp(3), 1f);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Theme.dp(440), -2);
        bl.topMargin = Theme.dp(12);
        panel.addView(b, bl);
        btn = new GlassButton(c, "Voltar ao Início");
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, -2);
        gl.topMargin = Theme.dp(28);
        panel.addView(btn, gl);
        btn.setOnClickListener(v -> host.focusNav());

        root.addView(panel, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }

    public void onBackToHome(View.OnClickListener l) { btn.setOnClickListener(l); }

    @Override public View view() { return root; }
    @Override public View defaultFocus() { return btn; }
    @Override public boolean onBack() { return false; }
    @Override public void onShow() {}
    @Override public void onHide() {}
}
