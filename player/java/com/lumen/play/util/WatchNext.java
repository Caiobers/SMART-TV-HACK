package com.lumen.play.util;

import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Build;

import java.util.Map;

/**
 * Publica o "Continuar Assistindo" do app no Watch Next do Android TV (tela inicial da TV e o launcher Lumen).
 * Cada filme/episódio começado vira um item com pôster, posição e duração; o clique abre direto no player.
 * O app só escreve os próprios itens (não precisa de permissão especial). Guardamos o id de cada linha.
 */
public final class WatchNext {
    private WatchNext() {}

    public static final String ACTION_RESUME = "com.lumen.play.RESUME";
    public static final String EXTRA_KEY = "wn_key", EXTRA_USER = "wn_user";
    private static final int MAX = 10;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("watchnext", 0); }

    /** Cria ou atualiza o item. Sai do Watch Next quando o vídeo terminou ou mal começou. */
    public static void publish(Context c, String usr, String skey, boolean episode, String title, String sub,
                               String poster, long pos, long dur) {
        if (Build.VERSION.SDK_INT < 26 || skey == null) return;
        if (pos < 30_000 || com.lumen.play.data.Db.isDone(c, pos, dur)) {
            remove(c, skey);
            return;
        }
        try {
            ContentValues v = new ContentValues();
            v.put(TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE, TvContract.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE);
            v.put(TvContract.WatchNextPrograms.COLUMN_TYPE, episode
                    ? TvContract.PreviewPrograms.TYPE_TV_EPISODE : TvContract.PreviewPrograms.TYPE_MOVIE);
            v.put(TvContract.WatchNextPrograms.COLUMN_TITLE, title);
            if (episode && sub != null) v.put(TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE, sub.trim());
            if (poster != null) {
                v.put(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI, poster);
                v.put(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, TvContract.PreviewPrograms.ASPECT_RATIO_2_3);
            }
            v.put(TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, (int) Math.min(Integer.MAX_VALUE, pos));
            v.put(TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS, (int) Math.min(Integer.MAX_VALUE, dur));
            v.put(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS, System.currentTimeMillis());
            v.put(TvContract.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID, skey);
            v.put(TvContract.WatchNextPrograms.COLUMN_BROWSABLE, 1);
            Intent i = new Intent(ACTION_RESUME).setPackage(c.getPackageName())
                    .setClassName(c.getPackageName(), c.getPackageName() + ".MainActivity")
                    .putExtra(EXTRA_KEY, skey).putExtra(EXTRA_USER, usr);
            v.put(TvContract.WatchNextPrograms.COLUMN_INTENT_URI, i.toUri(Intent.URI_INTENT_SCHEME));

            SharedPreferences p = prefs(c);
            long id = p.getLong(skey, -1);
            int n = 0;
            if (id >= 0) {
                n = c.getContentResolver().update(TvContract.buildWatchNextProgramUri(id), v, null, null);
            }
            if (n == 0) {
                Uri u = c.getContentResolver().insert(TvContract.WatchNextPrograms.CONTENT_URI, v);
                if (u == null) return;
                id = ContentUris.parseId(u);
            }
            p.edit().putLong(skey, id).putLong("t:" + skey, System.currentTimeMillis()).apply();
            trim(c);
        } catch (RuntimeException ignored) {
            // TV sem provedor de canais (ou recusou): o Continuar Assistindo do app segue funcionando
        }
    }

    public static void remove(Context c, String skey) {
        if (Build.VERSION.SDK_INT < 26 || skey == null) return;
        SharedPreferences p = prefs(c);
        long id = p.getLong(skey, -1);
        if (id < 0) return;
        try {
            c.getContentResolver().delete(TvContract.buildWatchNextProgramUri(id), null, null);
        } catch (RuntimeException ignored) {
            // já foi tirado pelo usuário na tela inicial
        }
        p.edit().remove(skey).remove("t:" + skey).apply();
    }

    /** Tira todos os itens publicados (histórico limpo). */
    public static void clear(Context c) {
        for (String k : prefs(c).getAll().keySet()) if (!k.startsWith("t:")) remove(c, k);
    }

    /** Mantém só os MAX mais recentes. */
    private static void trim(Context c) {
        Map<String, ?> all = prefs(c).getAll();
        while (true) {
            int count = 0;
            String oldest = null;
            long ot = Long.MAX_VALUE;
            for (String k : all.keySet()) {
                if (k.startsWith("t:")) continue;
                count++;
                Object t = all.get("t:" + k);
                long ts = t instanceof Long ? (Long) t : 0;
                if (ts < ot) {
                    ot = ts;
                    oldest = k;
                }
            }
            if (count <= MAX || oldest == null) return;
            remove(c, oldest);
            all = prefs(c).getAll();
        }
    }
}
