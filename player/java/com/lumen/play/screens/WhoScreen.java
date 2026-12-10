package com.lumen.play.screens;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.lumen.play.data.Users;
import com.lumen.play.design.Avatar;
import com.lumen.play.design.Theme;

/** "Quem está assistindo?": escolhe a pessoa ao abrir o app (ou em Ajustes). */
public final class WhoScreen implements Screen {
    public interface Listener { void onChosen(String userId); }

    private final FrameLayout root;
    private View first;

    public WhoScreen(Context c, Listener l) {
        root = new FrameLayout(c);
        root.setBackgroundColor(0xFF0A0A0C);
        root.setClickable(true);
        root.setClipChildren(false);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        TextView eb = Theme.eyebrow(c, "Holos TV");
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, -2);
        el.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(eb, el);
        TextView t = Theme.text(c, "Quem está assistindo?", Theme.T_HERO - 8, Theme.TEXT, Theme.BOLD);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Theme.dp(10);
        col.addView(t, tl);

        LinearLayout row = new LinearLayout(c);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        String active = Users.active(c);
        View activeView = null;
        for (String id : Users.all(c)) {
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setClipChildren(false);
            String name = Users.name(c, id);
            Avatar a = new Avatar(c, name, Users.color(c, id), true);
            a.setContentDescription(name);
            cell.addView(a, new LinearLayout.LayoutParams(Theme.dp(118), Theme.dp(118)));
            TextView n = Theme.text(c, name, Theme.T_HEADLINE + 1, Theme.TEXT2, Theme.SEMI);
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
            nl.topMargin = Theme.dp(18);
            cell.addView(n, nl);
            a.setOnFocusChangeListener((v, f) -> {
                n.setTextColor(f ? Theme.TEXT : Theme.TEXT2);
                n.animate().translationY(f ? Theme.dp(6) : 0).setDuration(Theme.DUR).setInterpolator(Theme.OUT).start();
            });
            a.setOnClickListener(v -> l.onChosen(id));
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Theme.dp(170), -2);
            row.addView(cell, cl);
            if (first == null) first = a;
            if (id.equals(active)) activeView = a;
        }
        if (activeView != null) first = activeView;
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
        rl.topMargin = Theme.dp(46);
        col.addView(row, rl);
        TextView hint = Theme.text(c, "Cada pessoa tem sua Minha Lista, favoritos e Continuar Assistindo.",
                Theme.T_CAPTION + 1, Theme.TEXT3, Theme.MED);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-2, -2);
        hl.topMargin = Theme.dp(44);
        col.addView(hint, hl);
        root.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }

    @Override public View view() { return root; }
    @Override public View defaultFocus() { return first; }
    @Override public boolean onBack() { return false; }
    @Override public void onShow() {}
    @Override public void onHide() {}
}
