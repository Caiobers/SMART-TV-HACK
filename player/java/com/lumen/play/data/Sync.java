package com.lumen.play.data;

import android.content.Context;
import android.net.Uri;
import android.util.JsonReader;
import android.util.JsonToken;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Baixa o catálogo da fonte configurada e grava no SQLite.
 * Tudo é lido em fluxo (JsonReader / linha a linha): nem o JSON nem a M3U inteira ficam na memória.
 */
final class Sync {
    private Sync() {}

    interface Progress { void on(String msg); }

    static final class AuthException extends IOException {
        AuthException(String m) { super(m); }
    }

    // ---------- HTTP ----------

    static HttpURLConnection open(Context c, String url) throws IOException {
        HttpURLConnection conn = null;
        // Segue redirecionamentos manualmente (o HttpURLConnection não troca de http para https sozinho).
        for (int hop = 0; hop < 5; hop++) {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", Store.ua(c));
            conn.setRequestProperty("Accept-Encoding", "gzip");
            int code = conn.getResponseCode();
            if (code >= 300 && code < 400 && conn.getHeaderField("Location") != null) {
                url = new URL(new URL(url), conn.getHeaderField("Location")).toString();
                conn.disconnect();
                continue;
            }
            if (code == 401 || code == 403) throw new AuthException("O servidor recusou o acesso (HTTP " + code + ").");
            if (code >= 400) throw new IOException("O servidor respondeu HTTP " + code + ".");
            return conn;
        }
        throw new IOException("Redirecionamentos demais.");
    }

    static InputStream body(HttpURLConnection conn) throws IOException {
        InputStream in = conn.getInputStream();
        if ("gzip".equalsIgnoreCase(conn.getContentEncoding())) in = new GZIPInputStream(in, 16384);
        return in;
    }

    // ---------- entrada ----------

    /** Sincroniza tudo. Lança IOException com mensagem amigável em pt-BR. */
    static void run(Context c, Progress p) throws IOException {
        if (Store.XTREAM.equals(Store.type(c))) {
            p.on("Entrando na conta…");
            login(c);
            p.on("Baixando canais ao vivo…");
            xtream(c, Db.LIVE, p);
            p.on("Baixando filmes…");
            try {
                xtream(c, Db.VOD, p);
            } catch (IOException e) {
                // Alguns planos não têm filmes: segue só com o ao vivo.
            }
        } else {
            p.on("Baixando a lista M3U…");
            m3u(c, Store.m3u(c), p);
        }
        Store.setLastSync(c, System.currentTimeMillis());
    }

    // ---------- Xtream Codes ----------

    static String api(Context c, String action) {
        Uri.Builder b = Uri.parse(Store.server(c) + "/player_api.php").buildUpon()
                .appendQueryParameter("username", Store.user(c))
                .appendQueryParameter("password", Store.pass(c));
        if (action != null) b.appendQueryParameter("action", action);
        return b.build().toString();
    }

    /** player_api.php sem ação: confere usuário/senha e guarda validade e telas da conta. */
    static void login(Context c) throws IOException {
        HttpURLConnection conn = open(c, api(c, null));
        String auth = null, status = null, exp = null, maxCon = null;
        try (JsonReader r = reader(conn)) {
            if (r.peek() != JsonToken.BEGIN_OBJECT) throw new AuthException("Usuário ou senha incorretos.");
            r.beginObject();
            while (r.hasNext()) {
                if ("user_info".equals(r.nextName()) && r.peek() == JsonToken.BEGIN_OBJECT) {
                    r.beginObject();
                    while (r.hasNext()) {
                        String k = r.nextName();
                        String v = str(r);
                        if ("auth".equals(k)) auth = v;
                        else if ("status".equals(k)) status = v;
                        else if ("exp_date".equals(k)) exp = v;
                        else if ("max_connections".equals(k)) maxCon = v;
                    }
                    r.endObject();
                } else {
                    r.skipValue();
                }
            }
            r.endObject();
        } catch (IllegalStateException | NumberFormatException e) {
            throw new AuthException("Resposta inesperada do servidor. Confira o endereço.");
        } finally {
            conn.disconnect();
        }
        if (!"1".equals(auth)) throw new AuthException("Usuário ou senha incorretos.");
        if (status != null && !"Active".equalsIgnoreCase(status)) throw new AuthException("Conta " + status + ".");
        StringBuilder acc = new StringBuilder("Conta ativa");
        if (exp != null && exp.matches("\\d{9,}")) {
            java.text.DateFormat f = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, new java.util.Locale("pt", "BR"));
            acc.append(" · vence em ").append(f.format(new java.util.Date(Long.parseLong(exp) * 1000)));
        }
        if (maxCon != null && !maxCon.isEmpty()) acc.append(" · ").append(maxCon).append(maxCon.equals("1") ? " tela" : " telas");
        Store.setAccount(c, acc.toString());
    }

    private static void xtream(Context c, String kind, Progress p) throws IOException {
        boolean live = Db.LIVE.equals(kind);
        Map<String, String> cats = new HashMap<>();
        java.util.List<String> catOrder = new java.util.ArrayList<>();
        HttpURLConnection conn = open(c, api(c, live ? "get_live_categories" : "get_vod_categories"));
        try (JsonReader r = reader(conn)) {
            if (r.peek() == JsonToken.BEGIN_ARRAY) {
                r.beginArray();
                while (r.hasNext()) {
                    String id = null, name = null;
                    r.beginObject();
                    while (r.hasNext()) {
                        String k = r.nextName();
                        if ("category_id".equals(k)) id = str(r);
                        else if ("category_name".equals(k)) name = str(r);
                        else r.skipValue();
                    }
                    r.endObject();
                    if (id != null) {
                        cats.put(id, name);
                        catOrder.add(id);
                    }
                }
                r.endArray();
            } else {
                r.skipValue();
            }
        } finally {
            conn.disconnect();
        }

        String base = Store.server(c) + (live ? "/live/" : "/movie/") + Uri.encode(Store.user(c)) + "/" + Uri.encode(Store.pass(c)) + "/";
        String liveExt = Store.liveExt(c);
        Db db = Db.get(c);
        conn = open(c, api(c, live ? "get_live_streams" : "get_vod_streams"));
        int n = 0;
        try (JsonReader r = reader(conn); Db.Writer w = db.new Writer(kind)) {
            for (String id : catOrder) w.cat(kind, id, cats.get(id));
            if (r.peek() != JsonToken.BEGIN_ARRAY) throw new IOException("O servidor não enviou a lista.");
            r.beginArray();
            while (r.hasNext()) {
                String sid = null, name = null, icon = null, cid = null, epg = null, ext = null, rating = null;
                long num = 0, added = 0;
                r.beginObject();
                while (r.hasNext()) {
                    String k = r.nextName();
                    switch (k) {
                        case "stream_id": sid = str(r); break;
                        case "name": name = str(r); break;
                        case "stream_icon": icon = str(r); break;
                        case "category_id": cid = str(r); break;
                        case "epg_channel_id": epg = str(r); break;
                        case "container_extension": ext = str(r); break;
                        case "rating": rating = str(r); break;
                        case "num": num = parseLong(str(r)); break;
                        case "added": added = parseLong(str(r)); break;
                        default: r.skipValue();
                    }
                }
                r.endObject();
                if (sid == null || name == null) continue;
                if (cid != null && !cats.containsKey(cid)) {
                    cats.put(cid, "Outros");
                    w.cat(kind, cid, "Outros");
                }
                String url = base + sid + "." + (live ? liveExt : (ext == null || ext.isEmpty() ? "mp4" : ext));
                w.item(kind, cid, "x:" + kind + ":" + sid, name.trim(), num, icon, url, epg, rating, added);
                if (++n % 2000 == 0) p.on((live ? "Canais: " : "Filmes: ") + n);
            }
            r.endArray();
            w.commit();
        } catch (IllegalStateException | NumberFormatException e) {
            throw new IOException("Lista em formato inesperado.");
        } finally {
            conn.disconnect();
        }
    }

    private static JsonReader reader(HttpURLConnection conn) throws IOException {
        JsonReader r = new JsonReader(new InputStreamReader(body(conn), StandardCharsets.UTF_8));
        r.setLenient(true);
        return r;
    }

    /** Lê qualquer valor simples como texto (o Xtream mistura números, textos e null). */
    private static String str(JsonReader r) throws IOException {
        JsonToken t = r.peek();
        if (t == JsonToken.NULL) {
            r.nextNull();
            return null;
        }
        if (t == JsonToken.STRING || t == JsonToken.NUMBER) return r.nextString();
        if (t == JsonToken.BOOLEAN) return r.nextBoolean() ? "1" : "0";
        r.skipValue();
        return null;
    }

    private static long parseLong(String s) {
        if (s == null) return 0;
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------- M3U / M3U8 ----------

    static void m3u(Context c, String url, Progress p) throws IOException {
        HttpURLConnection conn = null;
        InputStream in;
        if (url.startsWith("http://") || url.startsWith("https://")) {
            conn = open(c, url);
            in = body(conn);
        } else {
            in = c.getContentResolver().openInputStream(Uri.parse(url));
            if (in == null) throw new IOException("Não foi possível abrir a lista.");
        }
        Db db = Db.get(c);
        Map<String, String> liveCats = new HashMap<>(), vodCats = new HashMap<>();
        int n = 0;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8), 32768);
             Db.Writer wl = db.new Writer(Db.LIVE)) {
            // Filmes e séries da M3U vão para a aba Filmes; o resto é ao vivo. Uma transação só para os dois tipos.
            db.getWritableDatabase().delete("item", "kind=?", new String[] {Db.VOD});
            db.getWritableDatabase().delete("cat", "kind=?", new String[] {Db.VOD});
            String line, name = null, logo = null, group = null, epg = null, extGrp = null;
            boolean header = false;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (!header) {
                    if (line.startsWith("﻿")) line = line.substring(1);
                    header = true;
                    if (!line.startsWith("#EXTM3U") && !line.startsWith("#EXTINF")) {
                        throw new IOException("O link não é uma lista M3U.");
                    }
                }
                if (line.startsWith("#EXTINF")) {
                    name = title(line);
                    logo = attr(line, "tvg-logo");
                    group = attr(line, "group-title");
                    epg = attr(line, "tvg-id");
                    String tvgName = attr(line, "tvg-name");
                    if ((name == null || name.isEmpty()) && tvgName != null) name = tvgName;
                } else if (line.startsWith("#EXTGRP:")) {
                    extGrp = line.substring(8).trim();
                } else if (line.startsWith("#")) {
                    // #EXTVLCOPT e afins: ignorados
                } else if (name != null) {
                    String g = group != null && !group.isEmpty() ? group : (extGrp != null ? extGrp : "Sem categoria");
                    String lower = line.toLowerCase(java.util.Locale.ROOT);
                    boolean vod = lower.contains("/movie/") || lower.contains("/series/")
                            || lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".avi");
                    String kind = vod ? Db.VOD : Db.LIVE;
                    Map<String, String> cats = vod ? vodCats : liveCats;
                    if (!cats.containsKey(g)) {
                        cats.put(g, g);
                        wl.cat(kind, g, g);
                    }
                    n++;
                    wl.item(kind, g, "u:" + line, name, n, logo, line, epg, null, 0);
                    if (n % 2000 == 0) p.on("Itens: " + n);
                    name = null;
                    logo = null;
                    group = null;
                    epg = null;
                }
            }
            if (n == 0) throw new IOException("A lista está vazia.");
            wl.commit();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** Valor de atributo tipo tvg-logo="...". */
    static String attr(String line, String key) {
        String k = key + "=\"";
        int i = line.indexOf(k);
        if (i < 0) return null;
        int s = i + k.length();
        int e = line.indexOf('"', s);
        if (e < 0) return null;
        String v = line.substring(s, e).trim();
        return v.isEmpty() ? null : v;
    }

    /** Nome do canal: o texto depois da última vírgula fora de aspas. */
    static String title(String line) {
        boolean q = false;
        int comma = -1;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') q = !q;
            else if (ch == ',' && !q) comma = i;
        }
        return comma < 0 ? null : line.substring(comma + 1).trim();
    }
}
