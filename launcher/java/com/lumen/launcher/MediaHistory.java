package com.lumen.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Histórico próprio do "Continue Assistindo": o que estava tocando no YouTube, Spotify, IPTV etc.
 *
 * Nesta TV (low_ram) o Android não permite NotificationListener, e o Watch Next de outros apps é privilegiado.
 * Então, sempre que a tela inicial volta ao primeiro plano, lemos as sessões de mídia com
 * "dumpsys media_session" (exige android.permission.DUMP, concedida via ADB pelos scripts) e guardamos
 * título, subtítulo e posição. Nenhum serviço fica rodando em segundo plano.
 */
final class MediaHistory {
    private MediaHistory() {}

    static final String PERM_DUMP = "android.permission.DUMP";
    private static final int MAX = 12, PER_APP = 2;

    static boolean allowed(Context c) {
        return c.checkSelfPermission(PERM_DUMP) == PackageManager.PERMISSION_GRANTED;
    }

    private static final class Entry {
        String pkg, title, sub;
        long pos, when;
    }

    /** Lê as sessões de mídia atuais e atualiza o histórico salvo. Rodar fora da thread principal. */
    static synchronized void poll(Context c) {
        if (!allowed(c)) return;
        List<Entry> now = readSessions(c.getPackageName());
        if (now.isEmpty()) return;
        List<Entry> hist = read(c);
        for (Entry e : now) {
            Entry found = null;
            for (Entry h : hist) if (h.pkg.equals(e.pkg) && h.title.equals(e.title)) found = h;
            if (found != null) hist.remove(found);
            hist.add(0, e);
        }
        // No máximo PER_APP itens por app (o Spotify troca de faixa o tempo todo) e MAX no total.
        Map<String, Integer> count = new HashMap<>();
        List<Entry> keep = new ArrayList<>();
        for (Entry h : hist) {
            int n = count.containsKey(h.pkg) ? count.get(h.pkg) : 0;
            if (n >= PER_APP || keep.size() >= MAX) continue;
            count.put(h.pkg, n + 1);
            keep.add(h);
        }
        write(c, keep);
    }

    static synchronized List<ContinueRepo.Item> load(Context c) {
        List<ContinueRepo.Item> out = new ArrayList<>();
        for (Entry e : read(c)) {
            AppRepo.App a = AppRepo.get(e.pkg);
            if (a == null) continue; // app desinstalado
            ContinueRepo.Item it = new ContinueRepo.Item();
            it.kind = ContinueRepo.MEDIA;
            it.pkg = e.pkg;
            it.title = e.title;
            it.subtitle = e.sub == null || e.sub.isEmpty() ? a.label : a.label + " · " + e.sub;
            it.pos = e.pos;
            it.when = e.when;
            out.add(it);
        }
        return out;
    }

    static synchronized void remove(Context c, String pkg, String title) {
        List<Entry> hist = read(c);
        List<Entry> keep = new ArrayList<>();
        for (Entry h : hist) if (!(h.pkg.equals(pkg) && h.title.equals(title))) keep.add(h);
        write(c, keep);
    }

    // ------------------------------------------------------------------ dumpsys media_session

    private static List<Entry> readSessions(String self) {
        List<Entry> out = new ArrayList<>();
        java.lang.Process p = null;
        try {
            p = new ProcessBuilder("dumpsys", "media_session").redirectErrorStream(true).start();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            String pkg = null, title = null, sub = null;
            int state = 0;
            long pos = 0, updated = 0;
            String line;
            int lines = 0;
            while ((line = r.readLine()) != null && lines++ < 4000) {
                String t = line.trim();
                if (t.startsWith("package=")) {
                    add(out, self, pkg, title, sub, state, pos, updated);
                    pkg = t.substring(8).trim();
                    title = sub = null;
                    state = 0;
                    pos = updated = 0;
                } else if (pkg != null && t.startsWith("state=PlaybackState")) {
                    state = (int) num(t, "{state=", 0);
                    pos = num(t, " position=", 0);
                    updated = num(t, "updated=", 0);
                } else if (pkg != null && t.startsWith("metadata:") && t.contains("description=")) {
                    String d = t.substring(t.indexOf("description=") + 12);
                    // MediaDescription.toString() = "título, subtítulo, descrição" (sem escapar vírgulas).
                    // Música: o subtítulo é a lista de artistas (cheia de vírgulas) -> corta na 1ª vírgula.
                    // Vídeo: o título pode ter vírgulas e o canal raramente tem -> corta na penúltima.
                    int last = d.lastIndexOf(", ");
                    String head = last > 0 ? d.substring(0, last) : d;
                    boolean music = pkg.contains("spotify") || pkg.contains("music") || pkg.contains("deezer");
                    int cut = music ? head.indexOf(", ") : head.lastIndexOf(", ");
                    title = cut > 0 ? head.substring(0, cut) : head;
                    sub = cut > 0 ? head.substring(cut + 2) : null;
                } else if (t.startsWith("Sessions Stack") && pkg != null) {
                    add(out, self, pkg, title, sub, state, pos, updated);
                    pkg = null;
                }
            }
            add(out, self, pkg, title, sub, state, pos, updated);
        } catch (Exception ignored) {
            // sem permissão ou dumpsys indisponível
        } finally {
            if (p != null) p.destroy();
        }
        return out;
    }

    private static void add(List<Entry> out, String self, String pkg, String title, String sub,
                            int state, long pos, long updated) {
        if (pkg == null || pkg.equals(self) || ContinueRepo.isLiveTv(pkg)) return;
        if (title == null || title.isEmpty() || "null".equals(title)) return;
        if (sub != null && ("null".equals(sub) || sub.isEmpty())) sub = null;
        for (Entry e : out) if (e.pkg.equals(pkg) && e.title.equals(title)) return;
        Entry e = new Entry();
        e.pkg = pkg;
        e.title = title;
        e.sub = sub;
        // state 3 = tocando: a posição avançou desde a última atualização
        if (state == 3 && updated > 0) pos += Math.max(0, SystemClock.elapsedRealtime() - updated);
        e.pos = pos;
        e.when = System.currentTimeMillis();
        out.add(e);
    }

    private static long num(String s, String key, long def) {
        int i = s.indexOf(key);
        if (i < 0) return def;
        i += key.length();
        int j = i;
        while (j < s.length() && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '-')) j++;
        try {
            return Long.parseLong(s.substring(i, j));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    // ------------------------------------------------------------------ arquivo

    private static File file(Context c) { return new File(c.getFilesDir(), "media_history.json"); }

    private static List<Entry> read(Context c) {
        List<Entry> l = new ArrayList<>();
        File f = file(c);
        if (!f.isFile()) return l;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 256 * 1024)];
            int n = 0, k;
            while (n < b.length && (k = in.read(b, n, b.length - n)) > 0) n += k;
            JSONArray a = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Entry e = new Entry();
                e.pkg = o.getString("pkg");
                e.title = o.getString("title");
                e.sub = o.optString("sub", null);
                e.pos = o.optLong("pos");
                e.when = o.optLong("when");
                l.add(e);
            }
        } catch (Exception ignored) {
            // arquivo corrompido: começa do zero
        }
        return l;
    }

    private static void write(Context c, List<Entry> l) {
        try {
            JSONArray a = new JSONArray();
            for (Entry e : l) {
                JSONObject o = new JSONObject();
                o.put("pkg", e.pkg);
                o.put("title", e.title);
                if (e.sub != null) o.put("sub", e.sub);
                o.put("pos", e.pos);
                o.put("when", e.when);
                a.put(o);
            }
            File tmp = new File(c.getFilesDir(), "media_history.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(a.toString().getBytes(StandardCharsets.UTF_8));
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(file(c));
        } catch (Exception ignored) {
            // sem espaço: tenta de novo na próxima vez
        }
    }
}
