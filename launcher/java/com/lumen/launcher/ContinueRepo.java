package com.lumen.launcher;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Fonte da fileira "Continue Assistindo":
 * 1) Watch Next do Android TV (TvContract.WatchNextPrograms);
 * 2) histórico próprio do que tocou no YouTube, Spotify etc. (MediaHistory);
 * 3) sempre um card de retomada do IPTV quando ele não publica no Watch Next.
 */
final class ContinueRepo {
    private ContinueRepo() {}

    static final int WATCH_NEXT = 0, IPTV = 1, RECENT = 2, MEDIA = 3;
    static final String PERM_READ = "com.android.providers.tv.permission.READ_EPG_DATA";
    static final String PERM_ALL = "com.android.providers.tv.permission.ACCESS_WATCH_NEXT_PROGRAMS";

    private static final Uri WATCH_NEXT_URI = Uri.parse("content://android.media.tv/watch_next_program");
    /** Holos TV (player IPTV, mesma assinatura): entrega o próprio Continuar Assistindo com as colunas do Watch Next. */
    static final Uri HOLOS_URI = Uri.parse("content://com.lumen.play.continue/items");
    static final String HOLOS_PKG = "com.lumen.play";
    static final String PERM_HOLOS = "com.lumen.play.permission.READ_CONTINUE";
    private static final String[] PROJ = {
        "package_name", "title", "episode_title", "season_display_number", "episode_display_number",
        "poster_art_uri", "thumbnail_uri", "intent_uri", "last_playback_position_millis", "duration_millis",
        "last_engagement_time_utc_millis", "browsable", "poster_art_aspect_ratio", "thumbnail_aspect_ratio",
        "internal_provider_id",
    };
    private static final String[] IPTV_HINTS = {
        "omniplay", "omni play", "iptv", "tivimate", "smarters", "xciptv", "ottplayer", "perfect player", "perfectplayer", "m3u", "sparkle",
    };

    static final class Item {
        int kind;
        String pkg, title, subtitle, image, intentUri, providerId;
        long pos, dur, when;
        boolean playing;

        String key() {
            long pct = dur > 0 ? pos * 100 / dur : 0;
            return kind + "|" + pkg + "|" + title + "|" + pct + "|" + image;
        }
    }

    static List<Item> load(Context c, String iptvPkg) {
        List<Item> out = new ArrayList<>();
        readWatchNext(c, HOLOS_URI, out);
        readWatchNext(c, WATCH_NEXT_URI, out);
        MediaHistory.poll(c);
        for (Item m : MediaHistory.load(c)) {
            boolean dup = false;
            for (Item it : out) {
                if (it.pkg.equals(m.pkg) && it.title.equals(m.title)) dup = true;
                // O Holos TV já entrega o filme/episódio com pôster: a sessão de mídia dele seria repetida.
                if (HOLOS_PKG.equals(m.pkg) && HOLOS_PKG.equals(it.pkg)) dup = true;
            }
            if (!dup) out.add(m);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.when, a.when));
        Map<String, Long> usage = usage(c);

        // Só conteúdo (filmes, séries, vídeos) do Watch Next + o card do IPTV.
        // Apps recentes e a TV ao vivo/aberta não entram na fileira.

        AppRepo.App iptv = AppRepo.get(iptvPkg);
        if (iptv != null) {
            boolean has = false;
            for (Item it : out) if (iptv.pkg.equals(it.pkg)) has = true;
            if (!has) {
                Item it = new Item();
                it.kind = IPTV;
                it.pkg = iptv.pkg;
                it.title = "Retomar " + iptv.label;
                it.subtitle = "IPTV · continuar de onde parou";
                Long w = usage.get(iptv.pkg);
                it.when = w == null ? Long.MAX_VALUE : w;
                int idx = 0;
                while (idx < out.size() && out.get(idx).when > it.when) idx++;
                out.add(idx, it);
            }
        }
        SharedPreferences hidden = c.getSharedPreferences("continue_hidden", 0);
        List<Item> shown = new ArrayList<>();
        for (Item it : out) {
            // Removido pelo usuário: some até o item mudar (assistiu de novo, abriu o IPTV de novo).
            long h = hidden.getLong(hideKey(it), Long.MIN_VALUE);
            if (h != Long.MIN_VALUE && it.when <= h) continue;
            shown.add(it);
        }
        return shown;
    }

    private static String hideKey(Item it) { return it.kind + "|" + it.pkg + "|" + it.title; }

    /**
     * Tira um card do Continue Assistindo. O Holos TV apaga do próprio histórico; o histórico de mídia do launcher
     * apaga a entrada; o resto (Watch Next de outros apps, card do IPTV) fica escondido até ser assistido de novo.
     */
    static void remove(Context c, Item it) {
        if (HOLOS_PKG.equals(it.pkg) && it.providerId != null) {
            try {
                c.getContentResolver().delete(Uri.withAppendedPath(HOLOS_URI, Uri.encode(it.providerId)), null, null);
            } catch (Exception ignored) {
                // Holos TV antigo (sem remoção): cai no esconder abaixo
            }
        }
        if (it.kind == MEDIA) MediaHistory.remove(c, it.pkg, it.title);
        long when = it.when == Long.MAX_VALUE ? System.currentTimeMillis() : it.when;
        c.getSharedPreferences("continue_hidden", 0).edit().putLong(hideKey(it), when).apply();
    }

    private static void readWatchNext(Context c, Uri uri, List<Item> out) {
        try (Cursor cur = c.getContentResolver().query(uri, PROJ, null, null,
                "last_engagement_time_utc_millis DESC")) {
            if (cur == null) return;
            Set<String> seen = new HashSet<>();
            for (Item it : out) seen.add(it.pkg + "|" + it.title);
            while (cur.moveToNext() && out.size() < 12) {
                if (!cur.isNull(11) && cur.getInt(11) == 0) continue;
                Item it = new Item();
                it.kind = WATCH_NEXT;
                it.pkg = cur.getString(0);
                if (isLiveTv(it.pkg)) continue;
                it.title = cur.getString(1);
                if (it.title == null || !seen.add(it.pkg + "|" + it.title)) continue;

                String ep = cur.getString(2), season = cur.getString(3), epNum = cur.getString(4);
                StringBuilder sb = new StringBuilder();
                if (season != null && epNum != null) sb.append('T').append(season).append(":E").append(epNum);
                if (ep != null) {
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(ep);
                }
                AppRepo.App a = AppRepo.get(it.pkg);
                if (sb.length() == 0 && a != null) sb.append(a.label);
                it.subtitle = sb.toString();

                String poster = cur.getString(5), thumb = cur.getString(6);
                int posterAr = cur.isNull(12) ? -1 : cur.getInt(12);
                int thumbAr = cur.isNull(13) ? -1 : cur.getInt(13);
                // 0 = proporção 16:9
                if (thumb != null && thumbAr == 0) it.image = thumb;
                else if (poster != null && posterAr == 0) it.image = poster;
                else it.image = thumb != null ? thumb : poster;

                it.intentUri = cur.getString(7);
                it.pos = cur.getLong(8);
                it.dur = cur.getLong(9);
                it.when = cur.getLong(10);
                it.providerId = cur.getString(14);
                out.add(it);
            }
        } catch (Exception ignored) {
            // sem permissão ou provedor ausente: segue para o fallback
        }
    }

    @SuppressWarnings("deprecation")
    static boolean usageAllowed(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int mode = Build.VERSION.SDK_INT >= 29
                    ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                    : ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static Map<String, Long> usage(Context c) {
        Map<String, Long> m = new HashMap<>();
        if (!usageAllowed(c)) return m;
        try {
            UsageStatsManager u = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            List<UsageStats> l = u.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 14L * 86400000L, now);
            if (l == null) return m;
            for (UsageStats s : l) {
                if (s.getTotalTimeInForeground() <= 0) continue;
                Long prev = m.get(s.getPackageName());
                if (prev == null || s.getLastTimeUsed() > prev) m.put(s.getPackageName(), s.getLastTimeUsed());
            }
        } catch (RuntimeException ignored) {
            // sem histórico
        }
        return m;
    }

    /** TV ao vivo / TV aberta (app de TV do sistema e da Philips): fora do Continue Assistindo. */
    static boolean isLiveTv(String pkg) {
        if (pkg == null) return false;
        return pkg.startsWith("org.droidtv.") || pkg.equals("com.google.android.tv") || pkg.equals("com.android.tv")
                || pkg.startsWith("com.mediatek.wwtv") || pkg.contains("livetv") || pkg.contains("tvplayer");
    }

    static String detectIptv() {
        // Percorre as dicas na ordem (Omniplay antes de "iptv" genérico) e ignora a TV ao vivo do sistema.
        for (String h : IPTV_HINTS) {
            for (AppRepo.App a : AppRepo.all()) {
                if (isLiveTv(a.pkg)) continue;
                String s = (a.pkg + " " + a.label).toLowerCase(Locale.ROOT);
                if (s.contains(h)) return a.pkg;
            }
        }
        return null;
    }
}
