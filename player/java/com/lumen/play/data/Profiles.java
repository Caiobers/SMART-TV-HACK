package com.lumen.play.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Várias listas (perfis) na mesma TV. Cada uma tem seus ajustes e seu próprio banco
 * (catálogo, guia, favoritos e Continuar Assistindo), então trocar de lista é instantâneo.
 * A lista "1" usa os arquivos originais (play / play.db): quem já usava o app não perde nada.
 */
public final class Profiles {
    private Profiles() {}

    private static SharedPreferences reg(Context c) {
        return c.getApplicationContext().getSharedPreferences("profiles", Context.MODE_PRIVATE);
    }

    public static String active(Context c) { return reg(c).getString("active", "1"); }

    public static List<String> all(Context c) {
        String ids = reg(c).getString("ids", "1");
        return new ArrayList<>(Arrays.asList(ids.split(",")));
    }

    public static String prefsName(String id) { return "1".equals(id) ? "play" : "play_" + id; }

    public static String dbName(String id) { return "1".equals(id) ? "play.db" : "play_" + id + ".db"; }

    public static void setActive(Context c, String id) { reg(c).edit().putString("active", id).commit(); }

    /** Cria uma lista vazia e a deixa ativa. Devolve o id. */
    public static String create(Context c) {
        SharedPreferences r = reg(c);
        int next = r.getInt("next", 2);
        String id = String.valueOf(next);
        List<String> ids = all(c);
        ids.add(id);
        r.edit().putInt("next", next + 1).putString("ids", join(ids)).putString("active", id).commit();
        return id;
    }

    /** Apaga uma lista (ajustes e banco). Se era a ativa, ativa a primeira que sobrar. */
    public static void remove(Context c, String id) {
        List<String> ids = all(c);
        if (ids.size() <= 1 || !ids.remove(id)) return;
        Context app = c.getApplicationContext();
        if (id.equals(active(c))) Db.closeAll();
        app.getSharedPreferences(prefsName(id), Context.MODE_PRIVATE).edit().clear().commit();
        app.deleteSharedPreferences(prefsName(id));
        app.deleteDatabase(dbName(id));
        SharedPreferences.Editor e = reg(c).edit().putString("ids", join(ids));
        if (id.equals(active(c))) e.putString("active", ids.get(0));
        e.commit();
    }

    /** Nome para mostrar: conta Xtream (usuário @ servidor), "Lista M3U" ou "Lista nova". */
    public static String label(Context c, String id) {
        SharedPreferences p = c.getApplicationContext().getSharedPreferences(prefsName(id), Context.MODE_PRIVATE);
        String type = p.getString("type", "");
        if (Store.XTREAM.equals(type)) {
            String host = android.net.Uri.parse(p.getString("server", "")).getHost();
            return p.getString("user", "") + (host == null ? "" : " @ " + host);
        }
        if (Store.M3U.equals(type)) {
            String host = android.net.Uri.parse(p.getString("m3u", "")).getHost();
            return "M3U" + (host == null ? "" : " · " + host);
        }
        return "Lista nova";
    }

    private static String join(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String s : ids) {
            if (sb.length() > 0) sb.append(',');
            sb.append(s);
        }
        return sb.toString();
    }
}
