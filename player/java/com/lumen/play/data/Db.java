package com.lumen.play.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;

/**
 * Cache local em SQLite: categorias, canais/filmes, favoritos e histórico.
 * As telas leem direto por Cursor (só as linhas visíveis ficam na memória),
 * então listas com dezenas de milhares de itens não pesam na RAM.
 */
final class Db extends SQLiteOpenHelper {
    static final String LIVE = "live", VOD = "vod";

    private static Db inst;

    static synchronized Db get(Context c) {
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
        db.execSQL("CREATE TABLE item (_id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, cid TEXT, "
                + "skey TEXT NOT NULL, name TEXT NOT NULL, num INTEGER, logo TEXT, url TEXT NOT NULL, epg TEXT, "
                + "rating TEXT, added INTEGER)");
        db.execSQL("CREATE INDEX item_cat ON item (kind, cid, num)");
        db.execSQL("CREATE INDEX item_key ON item (skey)");
        db.execSQL("CREATE TABLE fav (skey TEXT PRIMARY KEY, kind TEXT, ts INTEGER)");
        db.execSQL("CREATE TABLE hist (skey TEXT PRIMARY KEY, kind TEXT, name TEXT, logo TEXT, url TEXT, "
                + "pos INTEGER, dur INTEGER, ts INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {}

    // ---------- leitura ----------

    /** Categorias de um tipo, na ordem do provedor, só as que têm itens. */
    Cursor categories(String kind) {
        return getReadableDatabase().rawQuery(
                "SELECT rowid AS _id, cid, name FROM cat WHERE kind=? AND EXISTS "
                        + "(SELECT 1 FROM item WHERE item.kind=cat.kind AND item.cid=cat.cid) ORDER BY pos",
                new String[] {kind});
    }

    static final String ITEM_COLS = "_id, name, num, logo, url, skey, epg, rating";
    static final int C_ID = 0, C_NAME = 1, C_NUM = 2, C_LOGO = 3, C_URL = 4, C_KEY = 5, C_EPG = 6, C_RATING = 7;

    /** cid null = todos do tipo. */
    Cursor items(String kind, String cid) {
        String order = LIVE.equals(kind) ? " ORDER BY num, _id" : " ORDER BY _id";
        if (cid == null) {
            return getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE kind=?" + order,
                    new String[] {kind});
        }
        return getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE kind=? AND cid=?" + order,
                new String[] {kind, cid});
    }

    Cursor favorites(String kind) {
        return getReadableDatabase().rawQuery("SELECT " + prefixed("i") + " FROM item i JOIN fav f ON f.skey=i.skey "
                + "WHERE i.kind=? GROUP BY i.skey ORDER BY f.ts DESC", new String[] {kind});
    }

    Cursor search(String kind, String q) {
        return getReadableDatabase().rawQuery("SELECT " + ITEM_COLS + " FROM item WHERE kind=? AND name LIKE ? "
                + "ORDER BY num, _id LIMIT 500", new String[] {kind, "%" + q + "%"});
    }

    int count(String kind) {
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

    /** Uma linha de item pelo _id (para o player trocar de canal). Devolve {name, url, skey, logo, num}. */
    String[] item(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT name, url, skey, logo, num, kind FROM item WHERE _id=?",
                new String[] {String.valueOf(id)})) {
            if (!c.moveToFirst()) return null;
            return new String[] {c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)};
        }
    }

    // ---------- favoritos e histórico ----------

    boolean isFav(String skey) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM fav WHERE skey=?", new String[] {skey})) {
            return c.moveToFirst();
        }
    }

    /** Alterna o favorito; devolve true se ficou favoritado. */
    boolean toggleFav(String skey, String kind) {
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

    void saveHistory(String skey, String kind, String name, String logo, String url, long pos, long dur) {
        ContentValues v = new ContentValues();
        v.put("skey", skey);
        v.put("kind", kind);
        v.put("name", name);
        v.put("logo", logo);
        v.put("url", url);
        v.put("pos", pos);
        v.put("dur", dur);
        v.put("ts", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("hist", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        getWritableDatabase().execSQL("DELETE FROM hist WHERE skey NOT IN (SELECT skey FROM hist ORDER BY ts DESC LIMIT 200)");
    }

    /** Posição salva (ms) de um filme, ou 0. */
    long resumePos(String skey) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT pos, dur FROM hist WHERE skey=?", new String[] {skey})) {
            if (!c.moveToFirst()) return 0;
            long pos = c.getLong(0), dur = c.getLong(1);
            if (pos < 30_000 || (dur > 0 && pos > dur - 90_000)) return 0;
            return pos;
        }
    }

    // ---------- escrita em lote (sincronização) ----------

    /** Grava um catálogo inteiro de um tipo dentro de uma transação; os dados antigos só somem se tudo der certo. */
    final class Writer implements AutoCloseable {
        private final SQLiteDatabase db = getWritableDatabase();
        private final SQLiteStatement insItem, insCat;
        private int catPos;

        Writer(String kind) {
            db.beginTransaction();
            db.delete("item", "kind=?", new String[] {kind});
            db.delete("cat", "kind=?", new String[] {kind});
            insItem = db.compileStatement("INSERT INTO item (kind, cid, skey, name, num, logo, url, epg, rating, added) "
                    + "VALUES (?,?,?,?,?,?,?,?,?,?)");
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
                  String epg, String rating, long added) {
            insItem.clearBindings();
            insItem.bindString(1, kind);
            bind(insItem, 2, cid);
            insItem.bindString(3, skey);
            insItem.bindString(4, name);
            insItem.bindLong(5, num);
            bind(insItem, 6, logo);
            insItem.bindString(7, url);
            bind(insItem, 8, epg);
            bind(insItem, 9, rating);
            insItem.bindLong(10, added);
            insItem.executeInsert();
        }

        void commit() {
            db.setTransactionSuccessful();
        }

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
