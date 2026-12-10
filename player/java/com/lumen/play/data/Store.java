package com.lumen.play.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/**
 * Configuração da fonte (Xtream Codes ou M3U) e preferências do player.
 * Fica só na TV (SharedPreferences privadas do app); nada disso vai para o repositório.
 */
final class Store {
    private Store() {}

    static final String XTREAM = "xtream", M3U = "m3u";
    /** User-Agent padrão: muitos servidores IPTV só liberam players conhecidos. Pode ser trocado nos ajustes. */
    static final String DEFAULT_UA = "VLC/3.0.20 LibVLC/3.0.20";

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("play", Context.MODE_PRIVATE);
    }

    static boolean configured(Context c) {
        String t = type(c);
        if (XTREAM.equals(t)) return !server(c).isEmpty() && !user(c).isEmpty();
        return M3U.equals(t) && !m3u(c).isEmpty();
    }

    static String type(Context c) { return sp(c).getString("type", ""); }
    static String server(Context c) { return sp(c).getString("server", ""); }
    static String user(Context c) { return sp(c).getString("user", ""); }
    static String pass(Context c) { return sp(c).getString("pass", ""); }
    static String m3u(Context c) { return sp(c).getString("m3u", ""); }
    static String epg(Context c) { return sp(c).getString("epg", ""); }
    /** "ts" (MPEG-TS, padrão) ou "m3u8" (HLS) para os canais ao vivo do Xtream. */
    static String liveExt(Context c) { return sp(c).getString("live_ext", "ts"); }
    static String ua(Context c) {
        String u = sp(c).getString("ua", "");
        return u.isEmpty() ? DEFAULT_UA : u;
    }
    static long lastSync(Context c) { return sp(c).getLong("last_sync", 0); }
    static String account(Context c) { return sp(c).getString("account", ""); }

    static void saveXtream(Context c, String server, String user, String pass) {
        sp(c).edit().putString("type", XTREAM).putString("server", normalizeServer(server))
                .putString("user", user.trim()).putString("pass", pass.trim()).putLong("last_sync", 0).apply();
    }

    static void saveM3u(Context c, String url) {
        sp(c).edit().putString("type", M3U).putString("m3u", url.trim()).putLong("last_sync", 0).apply();
    }

    static void setEpg(Context c, String url) { sp(c).edit().putString("epg", url == null ? "" : url.trim()).apply(); }
    static void setLiveExt(Context c, String ext) { sp(c).edit().putString("live_ext", ext).apply(); }
    static void setUa(Context c, String ua) { sp(c).edit().putString("ua", ua == null ? "" : ua.trim()).apply(); }
    static void setLastSync(Context c, long t) { sp(c).edit().putLong("last_sync", t).apply(); }
    static void setAccount(Context c, String s) { sp(c).edit().putString("account", s).apply(); }

    static void clear(Context c) { sp(c).edit().clear().apply(); }

    /** "host:porta", "http://host:porta/" ou o próprio link do player_api.php viram "http://host:porta". */
    static String normalizeServer(String s) {
        s = s.trim();
        if (s.isEmpty()) return s;
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
        int q = s.indexOf('?');
        if (q >= 0) s = s.substring(0, q);
        for (String tail : new String[] {"/player_api.php", "/get.php", "/xmltv.php", "/c/"}) {
            int i = s.indexOf(tail, 8);
            if (i >= 0) s = s.substring(0, i);
        }
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    /**
     * Muitos provedores entregam a "lista M3U" como link do Xtream (get.php?username=..&password=..).
     * Nesse caso usamos a API Xtream, que é bem mais leve e traz capas, sinopses e EPG.
     * Devolve {servidor, usuário, senha} ou null.
     */
    static String[] xtreamFromM3u(String url) {
        try {
            Uri u = Uri.parse(url.trim());
            String path = u.getPath();
            if (path == null || !path.endsWith("/get.php")) return null;
            String user = u.getQueryParameter("username"), pass = u.getQueryParameter("password");
            if (user == null || pass == null || user.isEmpty()) return null;
            String port = u.getPort() > 0 ? ":" + u.getPort() : "";
            return new String[] {u.getScheme() + "://" + u.getHost() + port, user, pass};
        } catch (RuntimeException e) {
            return null;
        }
    }
}
