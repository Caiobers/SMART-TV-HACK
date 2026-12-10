package com.lumen.play.screens;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.lumen.play.data.Db;
import com.lumen.play.data.Media;
import com.lumen.play.data.Sync;
import com.lumen.play.design.Actions;
import com.lumen.play.design.Art;
import com.lumen.play.design.Theme;
import com.lumen.play.util.Bg;
import com.lumen.play.util.Images;

/**
 * Página do filme (estilo tvOS): arte larga ao fundo, pôster, título, ano/gênero/duração,
 * sinopse do servidor (get_vod_info) e as ações Assistir, Minha Lista, Gostei e Não gostei.
 */
public final class MovieScreen implements Screen {
    private final Context c;
    private final Host host;
    private final Media m;
    private final FrameLayout root;
    private final ImageView backdrop, poster;
    private final TextView title, meta, plot;
    private final Actions actions;

    public MovieScreen(Context ctx, Host host, Media movie) {
        this.c = ctx;
        this.host = host;
        this.m = movie;
        root = new FrameLayout(c);
        root.setBackgroundColor(Theme.BG);
        root.setClipChildren(false);

        backdrop = new ImageView(c);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setAlpha(0.55f);
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(c);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {0xF50A0A0C, 0xC70A0A0C, 0x590A0A0C}));
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        View bottom = new View(c);
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0x000A0A0C, 0xE60A0A0C}));
        root.addView(bottom, new FrameLayout.LayoutParams(-1, Theme.dp(220), Gravity.BOTTOM));

        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        body.setPadding(Theme.dp(Theme.EDGE), Theme.dp(40), Theme.dp(Theme.EDGE), Theme.dp(40));
        root.addView(body, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout pf = new FrameLayout(c);
        pf.setBackground(new Art(Art.POSTER, m.seed, m.title));
        pf.setClipToOutline(true);
        pf.setElevation(Theme.dp(10));
        pf.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Theme.dp(Theme.R_POSTER));
            }
        });
        poster = new ImageView(c);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pf.addView(poster, new FrameLayout.LayoutParams(-1, -1));
        body.addView(pf, new LinearLayout.LayoutParams(Theme.dp(210), Theme.dp(315)));

        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setClipChildren(false);
        info.setClipToPadding(false);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(0, -2, 1f);
        il.leftMargin = Theme.dp(40);
        body.addView(info, il);

        info.addView(Theme.eyebrow(c, "FILME"));
        title = Theme.text(c, m.title, Theme.T_LARGE + 6, Theme.TEXT, Theme.HEAVY);
        title.setSingleLine(false);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title, lp(8));
        meta = Theme.text(c, "", Theme.T_BODY, Theme.TEXT2, Theme.MED);
        info.addView(meta, lp(10));
        plot = Theme.text(c, "Carregando sinopse…", Theme.T_BODY, Theme.TEXT2, Theme.REG);
        plot.setSingleLine(false);
        plot.setMaxLines(6);
        plot.setEllipsize(TextUtils.TruncateAt.END);
        plot.setLineSpacing(Theme.dp(3), 1f);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Theme.dp(560), -2);
        pl.topMargin = Theme.dp(16);
        info.addView(plot, pl);

        actions = new Actions(c, false);
        info.addView(actions, lp(28));
        actions.play.setOnClickListener(v -> host.playVod(m));
        actions.bind(m.skey, Db.VOD, host::hint);

        Images.load(poster, m.poster, Theme.dp(210), Theme.dp(315));
        bindMeta();
        load();
    }

    private static LinearLayout.LayoutParams lp(int topDp) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.topMargin = Theme.dp(topDp);
        return l;
    }

    private void bindMeta() {
        StringBuilder s = new StringBuilder();
        if (m.year != null) s.append(m.year);
        if (m.genre != null) s.append(s.length() > 0 ? "  ·  " : "").append(m.genre);
        if (m.durationMin > 0) {
            s.append(s.length() > 0 ? "  ·  " : "");
            if (m.durationMin >= 60) s.append(m.durationMin / 60).append(" h ");
            s.append(m.durationMin % 60).append(" min");
        }
        if (m.rating != null) s.append(s.length() > 0 ? "  ·  " : "").append("★ ").append(m.rating);
        if (m.age != null) s.append(s.length() > 0 ? "  ·  " : "").append(m.age.equals("L") ? "Livre" : m.age + " anos");
        meta.setText(s);
        meta.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
    }

    /** "Assistir" ou "Continuar de 12:34" (relido ao voltar do player). */
    private void refreshResume() {
        final String skey = m.skey;
        Bg.run(() -> {
            long resume = skey == null ? 0 : Db.get(c).resumePos(skey);
            Bg.ui(() -> actions.setPlayLabel(resume > 0 ? "Continuar de " + clock(resume) : "Assistir"));
        });
    }

    private void load() {
        refreshResume();
        Bg.net(() -> {
            try {
                Sync.vodInfo(c, m);
            } catch (Exception ignored) {
                // sem detalhes do servidor
            }
            Bg.ui(() -> {
                bindMeta();
                if (m.synopsis != null && !m.synopsis.isEmpty()) {
                    plot.setText(m.synopsis);
                    plot.setVisibility(View.VISIBLE);
                } else {
                    plot.setVisibility(View.GONE);
                }
                if (m.backdrop != null) Images.load(backdrop, m.backdrop, Theme.dp(480), Theme.dp(270));
                else if (m.poster != null) Images.load(backdrop, m.poster, Theme.dp(240), Theme.dp(360));
                Images.load(poster, m.poster, Theme.dp(210), Theme.dp(315));
            });
        });
    }

    private static String clock(long ms) {
        long s = ms / 1000, h = s / 3600, mi = (s % 3600) / 60, se = s % 60;
        return h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, mi, se)
                : String.format(java.util.Locale.US, "%d:%02d", mi, se);
    }

    @Override public View view() { return root; }
    @Override public View defaultFocus() { return actions.play; }
    @Override public boolean onBack() { return false; }
    @Override public void onShow() { refreshResume(); }
    @Override public void onHide() {}
}
