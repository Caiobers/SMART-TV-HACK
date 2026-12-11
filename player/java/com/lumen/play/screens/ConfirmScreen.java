package com.lumen.play.screens;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.lumen.play.design.GlassButton;
import com.lumen.play.design.Theme;

/** Janela de confirmação (ex.: "Deseja remover X da sua lista?"). O foco começa em Cancelar. */
public final class ConfirmScreen implements Screen {
    private final FrameLayout root;
    private final GlassButton no;

    public ConfirmScreen(Context c, Host host, String question, String yesLabel, Runnable onYes) {
        root = new FrameLayout(c);
        root.setBackgroundColor(0xB3000000);
        root.setClickable(true);
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setClipChildren(false);
        panel.setClipToPadding(false);
        panel.setPadding(Theme.dp(44), Theme.dp(36), Theme.dp(44), Theme.dp(32));
        panel.setBackground(Theme.glass(0xF016161B, Theme.RIM, Theme.R_PANEL));
        TextView q = Theme.text(c, question, Theme.T_TITLE + 2, Theme.TEXT, Theme.BOLD);
        q.setSingleLine(false);
        q.setMaxLines(3);
        q.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.addView(q, new LinearLayout.LayoutParams(Theme.dp(460), -2));
        LinearLayout row = new LinearLayout(c);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        GlassButton yes = new GlassButton(c, yesLabel);
        no = new GlassButton(c, "Cancelar");
        yes.setOnClickListener(v -> {
            host.closePopup();
            onYes.run();
        });
        no.setOnClickListener(v -> host.closePopup());
        row.addView(yes);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.leftMargin = Theme.dp(16);
        row.addView(no, nl);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
        rl.topMargin = Theme.dp(28);
        panel.addView(row, rl);
        root.addView(panel, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }

    @Override public View view() { return root; }
    @Override public View defaultFocus() { return no; }
    @Override public boolean onBack() { return false; }
    @Override public void onShow() {}
    @Override public void onHide() {}
}
