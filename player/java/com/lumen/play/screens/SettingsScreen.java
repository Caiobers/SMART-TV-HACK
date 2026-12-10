package com.lumen.play.screens;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.lumen.play.data.Db;
import com.lumen.play.data.Profiles;
import com.lumen.play.data.Store;
import com.lumen.play.design.GlassButton;
import com.lumen.play.design.GlassField;
import com.lumen.play.design.Theme;
import com.lumen.play.util.Bg;

/**
 * Ajustes: cadastrar a lista (Xtream Codes ou M3U), ver a conta, atualizar o catálogo
 * e escolher o formato do ao vivo. Painéis de vidro empilhados numa coluna central.
 */
public final class SettingsScreen implements Screen {
    private final Context c;
    private final Host host;
    private final ScrollView root;
    private final LinearLayout col;
    private LinearLayout accountPanel, formPanel, profilesPanel;
    private boolean confirmRemove;
    private TextView accountText, countsText, status;
    private GlassButton xtreamTab, m3uTab, enter, refresh, change, fmtTs, fmtHls;
    private GlassField server, user, pass, m3u;
    private boolean xtreamMode = true;

    public SettingsScreen(Context ctx, Host host) {
        this.c = ctx;
        this.host = host;
        root = new ScrollView(c);
        root.setVerticalScrollBarEnabled(false);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        root.setPadding(0, Theme.dp(104), 0, Theme.dp(80));
        FrameLayout holder = new FrameLayout(c);
        holder.setClipChildren(false);
        root.addView(holder, new FrameLayout.LayoutParams(-1, -2));
        col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        holder.addView(col, new FrameLayout.LayoutParams(Theme.dp(620), -2, Gravity.CENTER_HORIZONTAL));

        buildAccount();
        buildProfiles();
        buildForm();
        buildPlayback();
        buildNotebook();
        status = Theme.text(c, "", Theme.T_BODY, Theme.TEXT2, Theme.MED);
        status.setSingleLine(false);
        status.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(status, 1, lp(-1, 14));
        refreshState();
    }

    private LinearLayout panel(String eyebrow, String title) {
        LinearLayout p = new LinearLayout(c);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(Theme.dp(28), Theme.dp(24), Theme.dp(28), Theme.dp(26));
        p.setBackground(Theme.glass(0x8C16161B, Theme.RIM, Theme.R_PANEL));
        p.setClipChildren(false);
        p.setClipToPadding(false);
        p.addView(Theme.eyebrow(c, eyebrow));
        p.addView(Theme.text(c, title, Theme.T_TITLE + 2, Theme.TEXT, Theme.BOLD), lp(-2, 8));
        LinearLayout.LayoutParams l = lp(-1, col.getChildCount() == 0 ? 0 : 18);
        col.addView(p, l);
        return p;
    }

    private static LinearLayout.LayoutParams lp(int w, int topDp) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, -2);
        l.topMargin = Theme.dp(topDp);
        return l;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setClipChildren(false);
        r.setClipToPadding(false);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private void addButton(LinearLayout r, GlassButton b) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        if (r.getChildCount() > 0) l.leftMargin = Theme.dp(12);
        r.addView(b, l);
    }

    // ---------- conta ----------

    private void buildAccount() {
        accountPanel = panel("Sua lista", "Conta conectada");
        accountText = Theme.text(c, "", Theme.T_BODY, Theme.TEXT2, Theme.REG);
        accountText.setSingleLine(false);
        accountPanel.addView(accountText, lp(-1, 10));
        countsText = Theme.text(c, "", Theme.T_BODY, Theme.TEXT2, Theme.REG);
        accountPanel.addView(countsText, lp(-1, 6));
        LinearLayout r = row();
        refresh = new GlassButton(c, "Atualizar agora");
        change = new GlassButton(c, "Trocar lista");
        addButton(r, refresh);
        addButton(r, change);
        accountPanel.addView(r, lp(-2, 20));
        refresh.setOnClickListener(v -> host.sync());
        change.setOnClickListener(v -> {
            formPanel.setVisibility(View.VISIBLE);
            (xtreamMode ? server : m3u).requestFocus();
        });
    }

    // ---------- várias listas ----------

    private void buildProfiles() {
        profilesPanel = panel("Listas", "Suas listas nesta TV");
        TextView t = Theme.text(c, "Cada lista guarda seus próprios favoritos e o Continuar Assistindo. Trocar é instantâneo.",
                Theme.T_CAPTION + 1, Theme.TEXT3, Theme.REG);
        t.setSingleLine(false);
        profilesPanel.addView(t, lp(-1, 8));
        String active = Profiles.active(c);
        java.util.List<String> ids = Profiles.all(c);
        LinearLayout r = null;
        int n = 0;
        for (String id : ids) {
            if (n % 2 == 0) {
                r = row();
                profilesPanel.addView(r, lp(-2, n == 0 ? 18 : 12));
            }
            boolean on = id.equals(active);
            GlassButton b = new GlassButton(c, (on ? "\u2713\u2002" : "") + Profiles.label(c, id));
            b.setAlpha(on ? 1f : 0.75f);
            b.setOnClickListener(v -> host.switchProfile(id));
            addButton(r, b);
            n++;
        }
        LinearLayout actions = row();
        GlassButton add = new GlassButton(c, "+ Adicionar outra lista");
        add.setOnClickListener(v -> host.switchProfile(null));
        addButton(actions, add);
        if (ids.size() > 1) {
            GlassButton del = new GlassButton(c, "Remover esta lista");
            del.setOnClickListener(v -> {
                if (!confirmRemove) {
                    confirmRemove = true;
                    del.setText("Toque de novo para remover");
                    host.hint("Isso apaga esta lista, os favoritos e o histórico dela desta TV.");
                    del.postDelayed(() -> {
                        confirmRemove = false;
                        del.setText("Remover esta lista");
                    }, 5000);
                    return;
                }
                host.removeProfile();
            });
            addButton(actions, del);
        }
        profilesPanel.addView(actions, lp(-2, 18));
    }

    // ---------- formulário ----------

    private void buildForm() {
        formPanel = panel("Adicionar lista", "Xtream Codes ou M3U");
        TextView help = Theme.text(c, "Os dados ficam só nesta TV. Dica: dá para preencher pelo notebook com configurar-player.ps1.",
                Theme.T_CAPTION + 1, Theme.TEXT3, Theme.REG);
        help.setSingleLine(false);
        formPanel.addView(help, lp(-1, 8));

        LinearLayout seg = row();
        xtreamTab = new GlassButton(c, "Xtream Codes");
        m3uTab = new GlassButton(c, "Link M3U");
        addButton(seg, xtreamTab);
        addButton(seg, m3uTab);
        formPanel.addView(seg, lp(-2, 18));
        xtreamTab.setOnClickListener(v -> setMode(true));
        m3uTab.setOnClickListener(v -> setMode(false));

        server = new GlassField(c, "Servidor (ex.: http://servidor.com:8080)", false);
        user = new GlassField(c, "Usuário", false);
        pass = new GlassField(c, "Senha", true);
        m3u = new GlassField(c, "Link da lista M3U / M3U8", false);
        formPanel.addView(server, lp(-1, 18));
        formPanel.addView(user, lp(-1, 10));
        formPanel.addView(pass, lp(-1, 10));
        formPanel.addView(m3u, lp(-1, 18));
        server.setText(Store.server(c));
        user.setText(Store.user(c));
        m3u.setText(Store.m3u(c));

        enter = new GlassButton(c, "Entrar e baixar a lista");
        formPanel.addView(enter, lp(-2, 20));
        enter.setOnClickListener(v -> submit());
        setMode(!Store.M3U.equals(Store.type(c)));
    }

    private void setMode(boolean xtream) {
        xtreamMode = xtream;
        server.setVisibility(xtream ? View.VISIBLE : View.GONE);
        user.setVisibility(xtream ? View.VISIBLE : View.GONE);
        pass.setVisibility(xtream ? View.VISIBLE : View.GONE);
        m3u.setVisibility(xtream ? View.GONE : View.VISIBLE);
        xtreamTab.setAlpha(xtream ? 1f : 0.6f);
        m3uTab.setAlpha(xtream ? 0.6f : 1f);
    }

    private void submit() {
        if (host.syncing()) {
            host.hint("Aguarde: a lista ainda está sendo baixada.");
            return;
        }
        if (xtreamMode) {
            if (server.value().isEmpty() || user.value().isEmpty()) {
                host.hint("Preencha servidor e usuário.");
                return;
            }
            Store.saveXtream(c, server.value(), user.value(), pass.value());
        } else {
            String url = m3u.value();
            if (url.isEmpty()) {
                host.hint("Cole o link da lista M3U.");
                return;
            }
            String[] x = Store.xtreamFromM3u(url);
            if (x != null) {
                // Link do tipo get.php?username=...: usa a API Xtream, que traz capas e EPG.
                Store.saveXtream(c, x[0], x[1], x[2]);
                host.hint("Link Xtream reconhecido: usando a API completa.");
            } else {
                Store.saveM3u(c, url);
            }
        }
        pass.setText("");
        Bg.run(() -> {
            Db.get(c).clearCatalog();
            Bg.ui(host::sync);
        });
    }

    // ---------- reprodução ----------

    private void buildPlayback() {
        LinearLayout p = panel("Reprodução", "Canais ao vivo");
        TextView t = Theme.text(c, "MPEG-TS costuma abrir mais rápido. Use HLS se algum canal travar ou não abrir.",
                Theme.T_CAPTION + 1, Theme.TEXT3, Theme.REG);
        t.setSingleLine(false);
        p.addView(t, lp(-1, 8));
        LinearLayout r = row();
        fmtTs = new GlassButton(c, "MPEG-TS (.ts)");
        fmtHls = new GlassButton(c, "HLS (.m3u8)");
        addButton(r, fmtTs);
        addButton(r, fmtHls);
        p.addView(r, lp(-2, 18));
        fmtTs.setOnClickListener(v -> setFormat("ts"));
        fmtHls.setOnClickListener(v -> setFormat("m3u8"));
    }

    private void setFormat(String ext) {
        if (ext.equals(Store.liveExt(c))) return;
        Store.setLiveExt(c, ext);
        refreshState();
        if (Store.XTREAM.equals(Store.type(c))) {
            host.hint("Formato trocado. Atualizando a lista de canais…");
            host.sync();
        }
    }

    private void buildNotebook() {
        LinearLayout p = panel("Pelo notebook", "Sem digitar no controle");
        TextView t = Theme.text(c, "Na pasta C:\\Lumen rode  .\\configurar-player.ps1  e responda servidor, usuário e senha "
                + "(ou o link M3U). O app recebe tudo pela rede local e baixa a lista sozinho.",
                Theme.T_BODY, Theme.TEXT2, Theme.REG);
        t.setSingleLine(false);
        t.setLineSpacing(Theme.dp(3), 1f);
        p.addView(t, lp(-1, 10));
    }

    // ---------- estado ----------

    private void refreshState() {
        boolean conf = Store.configured(c);
        accountPanel.setVisibility(conf ? View.VISIBLE : View.GONE);
        // Lista nova ainda sem dados: mostra as outras para poder voltar.
        profilesPanel.setVisibility(conf || Profiles.all(c).size() > 1 ? View.VISIBLE : View.GONE);
        formPanel.setVisibility(conf ? View.GONE : View.VISIBLE);
        if (conf) {
            String src = Store.XTREAM.equals(Store.type(c))
                    ? Store.user(c) + " @ " + android.net.Uri.parse(Store.server(c)).getHost()
                    : "Lista M3U";
            String acc = Store.account(c);
            long last = Store.lastSync(c);
            accountText.setText(src + (acc.isEmpty() ? "" : "\n" + acc)
                    + (last > 0 ? "\nAtualizada " + DateUtils.getRelativeTimeSpanString(last).toString().toLowerCase() : ""));
            Bg.run(() -> {
                Db db = Db.get(c);
                int live = db.count(Db.LIVE), vod = db.count(Db.VOD), ser = db.count(Db.SERIES);
                Bg.ui(() -> countsText.setText(live + " canais · " + vod + " filmes · " + ser + " séries"));
            });
        }
        boolean ts = "ts".equals(Store.liveExt(c));
        fmtTs.setAlpha(ts ? 1f : 0.6f);
        fmtHls.setAlpha(ts ? 0.6f : 1f);
        fmtTs.setText(ts ? "\u2713\u2002MPEG-TS (.ts)" : "MPEG-TS (.ts)");
        fmtHls.setText(ts ? "HLS (.m3u8)" : "\u2713\u2002HLS (.m3u8)");
    }

    @Override public View view() { return root; }

    @Override
    public View defaultFocus() {
        return Store.configured(c) ? refresh : xtreamMode ? server : m3u;
    }

    @Override
    public boolean onBack() {
        if (Store.configured(c) && formPanel.getVisibility() == View.VISIBLE) {
            formPanel.setVisibility(View.GONE);
            refresh.requestFocus();
            return true;
        }
        return false;
    }

    @Override
    public void onShow() {
        refreshState();
        onSyncProgress(host.syncStatus(), host.syncing());
    }

    @Override public void onHide() {}

    @Override public void onCatalogChanged() { refreshState(); }

    @Override
    public void onSyncProgress(String s, boolean running) {
        status.setText(s);
        status.setVisibility(s == null || s.isEmpty() ? View.GONE : View.VISIBLE);
        enter.setEnabled(!running);
        refresh.setEnabled(!running);
        enter.setAlpha(running ? 0.5f : 1f);
        refresh.setAlpha(running ? 0.5f : 1f);
    }
}
