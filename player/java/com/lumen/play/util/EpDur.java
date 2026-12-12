package com.lumen.play.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadataRetriever;

import java.util.HashMap;
import java.util.Map;

/**
 * Duração dos episódios que o servidor não informa (só para séries da Minha Lista): pergunta ao próprio vídeo
 * (cabeçalho do arquivo) um episódio por vez e guarda para as próximas aberturas.
 */
public final class EpDur {
    private EpDur() {}

    /** O player está tocando: não abre outra conexão com o provedor (o plano limita as telas). */
    public static volatile boolean paused;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("ep_dur", Context.MODE_PRIVATE); }

    /** Minutos guardados, ou 0. */
    public static int get(Context c, String skey) { return sp(c).getInt(skey, 0); }

    static void put(Context c, String skey, int min) { sp(c).edit().putInt(skey, min).apply(); }

    /** Lê a duração do vídeo (minutos), ou 0 se não deu. */
    public static int probe(String url, String userAgent) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            Map<String, String> h = new HashMap<>();
            if (userAgent != null) h.put("User-Agent", userAgent);
            r.setDataSource(url, h);
            String ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long v = ms == null ? 0 : Long.parseLong(ms);
            return v > 0 ? (int) Math.max(1, Math.round(v / 60000.0)) : 0;
        } catch (Exception e) {
            return 0;
        } finally {
            try { r.release(); } catch (Exception ignored) {}
        }
    }

    /** Mede e guarda; devolve os minutos (0 se não deu). */
    public static int measure(Context c, String skey, String url, String userAgent) {
        int m = probe(url, userAgent);
        if (m > 0) put(c, skey, m);
        return m;
    }
}
