package com.lumen.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Carregador de imagens mínimo (sem bibliotecas): cache LRU de 6 MB, decodificação reduzida ao tamanho do card. */
final class Images {
    private Images() {}

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    static void clear() { CACHE.evictAll(); }

    static void load(Context c, String uri, ImageView iv, int w, int h) {
        iv.setTag(uri);
        Bitmap hit = CACHE.get(uri);
        if (hit != null) {
            iv.setImageBitmap(hit);
            return;
        }
        Context app = c.getApplicationContext();
        Bg.run(() -> {
            Bitmap b = null;
            try {
                byte[] data = read(app, uri);
                if (data != null) b = decode(data, w, h);
            } catch (Exception | OutOfMemoryError ignored) {
                // imagem indisponível: o card fica só com o fundo de vidro
            }
            if (b != null) CACHE.put(uri, b);
            final Bitmap fb = b;
            Bg.ui(() -> {
                if (fb != null && uri.equals(iv.getTag())) {
                    iv.setImageBitmap(fb);
                    iv.setAlpha(0f);
                    iv.animate().alpha(1f).setDuration(220).start();
                }
            });
        });
    }

    private static Bitmap decode(byte[] data, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (o.outWidth / (s * 2) >= w && o.outHeight / (s * 2) >= h) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
    }

    private static byte[] read(Context c, String uri) throws IOException {
        InputStream in;
        HttpURLConnection conn = null;
        if (uri.startsWith("http://") || uri.startsWith("https://")) {
            conn = (HttpURLConnection) new URL(uri).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setInstanceFollowRedirects(true);
            in = conn.getInputStream();
        } else {
            in = c.getContentResolver().openInputStream(Uri.parse(uri));
        }
        if (in == null) return null;
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > 10 * 1024 * 1024) return null;
            }
            return bo.toByteArray();
        } finally {
            in.close();
            if (conn != null) conn.disconnect();
        }
    }

    /** Decodifica uma imagem grande já reduzida para cobrir w x h (papel de parede). */
    static Bitmap decodeCover(Context c, Uri u, int w, int h) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(u)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            if (o.outWidth <= 0) return null;
            int s = 1;
            while (o.outWidth / (s * 2) >= w && o.outHeight / (s * 2) >= h) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            Bitmap b;
            try (InputStream in = c.getContentResolver().openInputStream(u)) {
                b = BitmapFactory.decodeStream(in, null, o2);
            }
            if (b == null) return null;
            float scale = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
            if (scale < 0.8f) {
                Bitmap sc = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * scale), Math.round(b.getHeight() * scale), true);
                if (sc != b) b.recycle();
                b = sc;
            }
            return b;
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }
}
