package com.lumen.play;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.lumen.play.design.Ambient;
import com.lumen.play.design.NavBar;
import com.lumen.play.design.Theme;
import com.lumen.play.screens.HomeScreen;
import com.lumen.play.screens.PlaceholderScreen;
import com.lumen.play.screens.Screen;

/** Casca do app: fundo ambiente, barra de abas flutuante e a tela da aba atual. */
public final class MainActivity extends Activity implements Screen.Host, NavBar.Listener {
    private final Ambient ambient = new Ambient();
    private final Screen[] screens = new Screen[NavBar.TABS.length];
    private FrameLayout stage;
    private NavBar nav;
    private TextView hud;
    private Screen current;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.init(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(ambient);
        root.setClipChildren(false);

        stage = new FrameLayout(this);
        stage.setClipChildren(false);
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));

        nav = new NavBar(this);
        nav.setListener(this);
        root.addView(nav, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        hud = Theme.text(this, "", Theme.T_BODY, Theme.TEXT, Theme.MED);
        hud.setPadding(Theme.dp(22), Theme.dp(13), Theme.dp(22), Theme.dp(13));
        hud.setBackground(Theme.glass(0xD916161B, 0x33FFFFFF, Theme.R_PILL));
        hud.setElevation(Theme.dp(16));
        hud.setAlpha(0f);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hl.bottomMargin = Theme.dp(36);
        root.addView(hud, hl);

        setContentView(root);
        show(NavBar.HOME, false);
        root.post(() -> current.defaultFocus().requestFocus());
    }

    private Screen screen(int i) {
        if (screens[i] != null) return screens[i];
        Screen s;
        switch (i) {
            case NavBar.HOME:
                s = new HomeScreen(this, this);
                break;
            case NavBar.LIVE:
                s = new PlaceholderScreen(this, this, "TV ao Vivo",
                        "Categorias à esquerda, canais com logotipo, programa atual e progresso do EPG, e prévia antes da tela cheia.");
                break;
            case NavBar.MOVIES:
                s = new PlaceholderScreen(this, this, "Filmes",
                        "Grade de pôsteres por categoria, com página de detalhes, trailer e retomada de onde parou.");
                break;
            case NavBar.SERIES:
                s = new PlaceholderScreen(this, this, "Séries",
                        "Temporadas e episódios com miniatura 16:9, progresso por episódio e próximo episódio automático.");
                break;
            case NavBar.SEARCH:
                s = new PlaceholderScreen(this, this, "Busca",
                        "Teclado em grade para o controle remoto, com resultados de canais, filmes e séries enquanto você digita.");
                break;
            default:
                s = new PlaceholderScreen(this, this, "Ajustes",
                        "Perfis e listas (Xtream Codes e M3U), guia de programação (XMLTV), formato do ao vivo e controle parental.");
        }
        if (s instanceof PlaceholderScreen) ((PlaceholderScreen) s).onBackToHome(v -> goHome());
        screens[i] = s;
        return s;
    }

    private void show(int i, boolean animate) {
        Screen next = screen(i);
        if (next == current) return;
        if (current != null) {
            current.onHide();
            final View old = current.view();
            old.animate().alpha(0f).setDuration(Theme.DUR_FAST).setInterpolator(Theme.OUT)
                    .withEndAction(() -> {
                        if (current == null || current.view() != old) stage.removeView(old);
                    }).start();
        }
        current = next;
        View v = next.view();
        v.animate().cancel();
        if (v.getParent() == null) stage.addView(v, new FrameLayout.LayoutParams(-1, -1));
        if (animate) {
            v.setAlpha(0f);
            v.setTranslationY(Theme.dp(14));
            v.animate().alpha(1f).translationY(0).setDuration(Theme.DUR_SLOW).setInterpolator(Theme.OUT).start();
        } else {
            v.setAlpha(1f);
        }
        next.onShow();
    }

    private void goHome() {
        nav.select(NavBar.HOME, true);
        nav.tab(NavBar.HOME).requestFocus();
    }

    // ---------- NavBar.Listener ----------

    @Override
    public void onTab(int index) { show(index, true); }

    // ---------- Screen.Host ----------

    @Override public void setAmbient(int color) { ambient.setColor(color, true); }

    @Override public void setNavHidden(boolean hidden) { nav.setHidden(hidden); }

    @Override public void focusNav() { goHome(); }

    @Override
    public void hint(String message) {
        hud.setText(message);
        hud.animate().cancel();
        hud.setTranslationY(Theme.dp(10));
        hud.animate().alpha(1f).translationY(0).setDuration(Theme.DUR).setInterpolator(Theme.OUT).start();
        hud.removeCallbacks(hideHud);
        hud.postDelayed(hideHud, 2600);
    }

    private final Runnable hideHud = () ->
            hud.animate().alpha(0f).translationY(Theme.dp(10)).setDuration(Theme.DUR).setInterpolator(Theme.OUT).start();

    // ---------- Voltar ----------

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            event.startTracking();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && event.isTracking() && !event.isCanceled()) {
            if (current != null && current.onBack()) return true;
            View f = getCurrentFocus();
            boolean onNav = f != null && isDescendant(nav, f);
            if (nav.selected() != NavBar.HOME) {
                goHome();
                return true;
            }
            if (!onNav) {
                nav.tab(NavBar.HOME).requestFocus();
                return true;
            }
            finish();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    private static boolean isDescendant(View parent, View v) {
        while (v != null) {
            if (v == parent) return true;
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        return false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (current != null) current.onShow();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (current != null) current.onHide();
    }
}
