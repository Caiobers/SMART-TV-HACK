package com.lumen.play.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;

import java.util.ArrayList;
import java.util.List;

/**
 * Cache local em SQLite: categorias, canais/filmes/séries, favoritos e histórico.
 * As telas leem direto por Cursor (só as linhas visíveis ficam na memória),
 * então listas com dezenas de milhares de itens não pesam na RAM.
 */
public final class Db extends SQLiteOpenHelper {
    public static final String LIVE = "live", VOD = "vod", SERIES = "series", EPISODE = "episode";
    /** Categoria virtual de favoritos (usada pelas listas e pelo player). */
    public static final String CAT_FAV = "\u0001fav", CAT_ALL = "\u0001all";

    private static Db inst;

    public static synchronized Db get(Context c) {
        if (inst == null) inst = new Db(c.getApplicationContext());
        return inst;
    }

    private Db(Context c) { super(c, "play.db", null, 1); }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.enableWriteAheadLogging();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE cat (kind TEXT NOT NULL, cid TEXT NOT NULL, name TEXT NOT NULL, pos INTEGER, "
                + "PRIMARY KEY (kind, cid))");
        // skey: identidade estável do item (id do Xtream ou URL da M3U), usada por favoritos e histórico.
        // sid: id do Xtream (para get_vod_info / get_series_info / get_short_epg).
        db.execSQL("CREATE TABLE item (_id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, cid TEXT, "
                + "skey TEXT NOT NULL, name TEXT NOT NULL, num INTEGER, logo TEXT, url TEXT NOT NULL, epg TEXT, "
                + "rating TEXT, added INTEGER, sid TEXT)");
        db.execSQL("CREATE INDEX item_cat ON item (kind, cid, num)");
        db.execSQL("CREATE INDEX item_key ON item (skey)");
        db.execSQL("CREATE INDEX item_added ON item (kind, added)");
        db.execSQL("CREATE TABLE fav (skey TEXT PRIMARY KEY, kind TEXT, ts INTEGER)");
        db.execSQL("CREATE TABLE hist (skey TEXT PRIMARY KEY, kind TEXT, name TEXT, sub TEXT, logo TEXT, url TEXT, "
                + "pos INTEGER, dur INTEGER, ts INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {}

    /** Apaga o catálogo (ao trocar de lista). Favoritos e histórico ficam. */
    public void clearCatalog() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("item", null, null);
        db.delete("cat", null, null);
    }

    // ---------- leitura ----------

    /** Categorias de um tipo, na ordem do provedor, só as que têm itens. Colunas: _id, cid, name. */
    public Cursor categories(String kind) {
        return getReadableDatabase().rawQuery(
                "SELECT rowid AS _id, cid, name FROM cat WHERE kind=? AND EXISTS "
                        + "(SELECT 1 FROM item WHERE item.kind=cat.kind AND item.cid=cat.cid) ORDER BY pos",
                new String[] {kind});
    }

    public static final String ITEM_COLS = "_id, name, num, logo, url, skey, epg, rating, sid, kind";
    public static final int C_ID = 0, C_NAME = 1, C_NUM = 2, C_LOGO = 3, C_URL = 4, C_KEY = 5, C_EPG = 6, C_RATING = 7,
            C_SID = 8, C_KIND = 9;

    /** Itens de uma categoria; cid = {@link #CAT_ALL} para todos e {@link #CAT_FAV} para favoritos. */
    public Cursor items(String kind, String cid) {
        if (CAT_FAV.equals(cid)) return favorites(kind, -1);
        String order = LIVE.equals(kind) ? " ORDER BY num, _id" : " ORDER BY _id";
        if (cid == null || CAT_ALL.equals(cid)) {
            return getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE kind=?" + order,
                    new String[] {kind});
        }
        return getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE kind=? AND cid=?" + order,
                new String[] {kind, cid});
    }

    public Cursor favorites(String kind, int limit) {
        return getReadableDatabase().rawQuery("SELECT " + prefixed("i") + " FROM item i JOIN fav f ON f.skey=i.skey "
                + "WHERE i.kind=? GROUP BY i.skey ORDER BY f.ts DESC" + (limit > 0 ? " LIMIT " + limit : ""),
                new String[] {kind});
    }

    public Cursor recent(String kind, int limit) {
        return getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE kind=? "
                + "ORDER BY (logo IS NULL), added DESC, _id DESC LIMIT " + limit, new String[] {kind});
    }

    public Cursor search(String kind, String q, int limit) {
        return getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE kind=? AND name LIKE ? "
                + "ORDER BY num, _id LIMIT " + limit, new String[] {kind, "%" + q + "%"});
    }

    public int count(String kind) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM item WHERE kind=?", new String[] {kind})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private static String prefixed(String p) {
        StringBuilder sb = new StringBuilder();
        for (String col : ITEM_COLS.split(", ")) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(p).append('.').append(col);
        }
        return sb.toString();
    }

    /** Lê a linha atual de um cursor com {@link #ITEM_COLS} para um {@link Media}. */
    public static Media media(Cursor c) {
        String kind = c.getString(C_KIND);
        int k = LIVE.equals(kind) ? Media.CHANNEL : SERIES.equals(kind) ? Media.SERIES : Media.MOVIE;
        Media m = new Media(k, c.getLong(C_ID), c.getString(C_NAME));
        m.number = c.getInt(C_NUM);
        m.poster = c.getString(C_LOGO);
        m.url = c.getString(C_URL);
        m.skey = c.getString(C_KEY);
        m.epg = c.getString(C_EPG);
        m.sid = c.getString(C_SID);
        m.dbKind = kind;
        String r = c.getString(C_RATING);
        if (r != null && !r.isEmpty() && !"0".equals(r)) m.rating = r;
        return m;
    }

    public List<Media> list(Cursor c) {
        List<Media> out = new ArrayList<>();
        try {
            while (c.moveToNext()) out.add(media(c));
        } finally {
            c.close();
        }
        return out;
    }

    public Media item(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE _id=?",
                new String[] {String.valueOf(id)})) {
            return c.moveToFirst() ? media(c) : null;
        }
    }

    // ---------- favoritos e histórico ----------

    public boolean isFav(String skey) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM fav WHERE skey=?", new String[] {skey})) {
            return c.moveToFirst();
        }
    }

    /** Alterna o favorito; devolve true se ficou favoritado. */
    public boolean toggleFav(String skey, String kind) {
        SQLiteDatabase db = getWritableDatabase();
        if (isFav(skey)) {
            db.delete("fav", "skey=?", new String[] {skey});
            return false;
        }
        ContentValues v = new ContentValues();
        v.put("skey", skey);
        v.put("kind", kind);
        v.put("ts", System.currentTimeMillis());
        db.insertWithOnConflict("fav", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        return true;
    }

    public void saveHistory(String skey, String kind, String name, String sub, String logo, String url, long pos, long dur) {
        ContentValues v = new ContentValues();
        v.put("skey", skey);
        v.put("kind", kind);
        v.put("name", name);
        v.put("sub", sub);
        v.put("logo", logo);
        v.put("url", url);
        v.put("pos", pos);
        v.put("dur", dur);
        v.put("ts", System.currentTimeMillis());
        SQLiteDatabase db = getWritableDatabase();
        db.insertWithOnConflict("hist", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        db.execSQL("DELETE FROM hist WHERE skey NOT IN (SELECT skey FROM hist ORDER BY ts DESC LIMIT 200)");
    }

    public void removeHistory(String skey) {
        getWritableDatabase().delete("hist", "skey=?", new String[] {skey});
    }

    /** Posição salva (ms) de um filme/episódio, ou 0 se não vale retomar. */
    public long resumePos(String skey) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT pos, dur FROM hist WHERE skey=?", new String[] {skey})) {
            if (!c.moveToFirst()) return 0;
            long pos = c.getLong(0), dur = c.getLong(1);
            if (pos < 30_000 || (dur > 0 && pos > dur - 90_000)) return 0;
            return pos;
        }
    }

    /** "Continuar Assistindo": filmes e episódios começados e não terminados, mais recentes primeiro. */
    public List<Media> continueWatching(int limit) {
        List<Media> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT skey, kind, name, sub, logo, url, pos, dur FROM hist "
                + "WHERE kind IN ('vod','episode') AND pos > 30000 AND (dur <= 0 OR pos < dur - 90000) "
                + "ORDER BY ts DESC LIMIT " + limit, null)) {
            while (c.moveToNext()) {
                Media m = new Media(EPISODE.equals(c.getString(1)) ? Media.EPISODE : Media.MOVIE,
                        c.getString(0).hashCode(), c.getString(2));
                m.skey = c.getString(0);
                m.dbKind = c.getString(1);
                m.subtitle = c.getString(3);
                m.poster = c.getString(4);
                m.url = c.getString(5);
                long pos = c.getLong(6), dur = c.getLong(7);
                if (dur > 0) {
                    m.progress = pos / (float) dur;
                    m.remainingMin = (int) Math.max(1, (dur - pos) / 60000);
                }
                m.resumeMs = pos;
                out.add(m);
            }
        }
        return out;
    }

    // ---------- escrita em lote (sincronização) ----------

    /** Grava um catálogo inteiro dentro de uma transação; os dados antigos só somem se tudo der certo. */
    public final class Writer implements AutoCloseable {
        private final SQLiteDatabase db = getWritableDatabase();
        private final SQLiteStatement insItem, insCat;
        private int catPos;

        Writer(String... kinds) {
            db.beginTransaction();
            for (String kind : kinds) {
                db.delete("item", "kind=?", new String[] {kind});
                db.delete("cat", "kind=?", new String[] {kind});
            }
            insItem = db.compileStatement("INSERT INTO item (kind, cid, skey, name, num, logo, url, epg, rating, added, sid) "
                    + "VALUES (?,?,?,?,?,?,?,?,?,?,?)");
            insCat = db.compileStatement("INSERT OR IGNORE INTO cat (kind, cid, name, pos) VALUES (?,?,?,?)");
        }

        void cat(String kind, String cid, String name) {
            insCat.clearBindings();
            insCat.bindString(1, kind);
            insCat.bindString(2, cid);
            insCat.bindString(3, name == null || name.isEmpty() ? "Sem categoria" : name);
            insCat.bindLong(4, catPos++);
            insCat.executeInsert();
        }

        void item(String kind, String cid, String skey, String name, long num, String logo, String url,
                  String epg, String rating, long added, String sid) {
            insItem.clearBindings();
            insItem.bindString(1, kind);
            bind(insItem, 2, cid);
            insItem.bindString(3, skey);
            insItem.bindString(4, name);
            insItem.bindLong(5, num);
            bind(insItem, 6, logo);
            insItem.bindString(7, url == null ? "" : url);
            bind(insItem, 8, epg);
            bind(insItem, 9, rating);
            insItem.bindLong(10, added);
            bind(insItem, 11, sid);
            insItem.executeInsert();
        }

        void commit() { db.setTransactionSuccessful(); }

        @Override
        public void close() {
            insItem.close();
            insCat.close();
            db.endTransaction();
        }

        private void bind(SQLiteStatement s, int i, String v) {
            if (v == null || v.isEmpty()) s.bindNull(i);
            else s.bindString(i, v);
        }
    }
}
