package com.lumen.launcher;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.util.Log;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Proteção de tela estilo Apple TV Aerial: vídeo aéreo em tela cheia, mudo, com MediaPlayer nativo
 * (sem Media3/ExoPlayer, para o APK continuar minúsculo). Lista vem de um feed JSON aberto, fica em
 * cache em files/aerial.json e tem uma lista embutida como reserva. Só existe enquanto está na tela:
 * ao fechar, o player é liberado e a view sai da hierarquia.
 */
final class AerialScreensaver extends FrameLayout implements SurfaceHolder.Callback {
    static final String TAG = "LumenAerial";

    /** Feed público do projeto AerialViews (redireciona para raw.githubusercontent.com). */
    static final String FEED = "https://github.com/theothernt/AerialViews/raw/HEAD/app/src/main/res/raw/tvos26.json";
    private static final long FEED_MAX_AGE = 7L * 24 * 3600 * 1000;
    private static final int PREPARE_TIMEOUT_MS = 15000;
    private static final int FADE_IN_MS = 800, FADE_OUT_MS = 450, HINT_MS = 8000;

    private static final String BASE = "https://sylvan.apple.com/itunes-assets/Aerials116/v4/";
    private static final String HEVC = BASE + "5f/8d/d7/5f8dd7a6-37aa-cf2f-8b06-931ea6a4054f/comp_";
    private static final String AVC = BASE + "97/e9/06/97e90616-1227-c670-6118-bd5ae991b43b/comp_";
    /** Reserva embutida (nome do local, id do arquivo na Apple). */
    private static final String[][] FALLBACK = {
            {"Coreia e Japão à noite", "GMT026_363A_103NC_E1027_KOREA_JAPAN_NIGHT_v18_SDR_PS_20180907"},
            {"Antártida", "GMT110_112NC_364D_1054_AURORA_ANTARTICA__COMP_FINAL_v34_PS_SDR_20181107"},
            {"Caribe", "A105_C002_v06_SDR_FINAL_25062018"},
            {"África e Oriente Médio", "A103_C002_0205DG_v12_SDR_FINAL_20180706"},
            {"Delta do Nilo", "A050_C004_1027V8_v16_SDR_FINAL_20180706"},
            {"Caribe ao dia", "GMT308_139K_142NC_CARIBBEAN_DAY_v09_SDR_FINAL_22062018"},
            {"África Ocidental aos Alpes", "A001_C004_1207W5_v23_SDR_FINAL_20180706"},
            {"Atlântico, Espanha e França", "A001_C001_120530_v04_SDR_FINAL_20180706"},
            {"Aurora na América do Norte", "GMT314_139M_170NC_NORTH_AMERICA_AURORA__COMP_v22_SDR_20181206_v12CC"},
            {"Sul da Califórnia a Baja", "A114_C001_0305OT_v10_SDR_FINAL_22062018"},
    };

    static final class Clip {
        final String label, hd, h264, uhd;

        Clip(String label, String hd, String h264, String uhd) {
            this.label = label;
            this.hd = hd;
            this.h264 = h264;
            this.uhd = uhd;
        }

        /**
         * 1080p H.264 (8 bits, decodifica limpo em qualquer TV) → 1080p HEVC; com 4K ligado tenta 4K SDR
         * primeiro. Nunca HDR/Dolby Vision.
         */
        String url(boolean want4k) {
            if (want4k && uhd != null) return uhd;
            return h264 != null ? h264 : hd != null ? hd : uhd;
        }
    }

    private final Activity act;
    private final Runnable onClosed;
    private final boolean want4k;
    private final SurfaceView video;
    /** Véu preto sobre o vídeo: o fade é feito nele (SurfaceView não acompanha alpha). */
    private final View cover;
    private final TextView place, hint;
    private final TopBar clock;
    private final Random rnd = new Random();
    private final Runnable timeout = this::onTimeout;

    /** Resultado do teste de conexão (vale até o app fechar). */
    private static volatile boolean probed, useHttp;
    private List<Clip> clips = new ArrayList<>();
    private MediaPlayer mp;
    private Surface surface;
    private Clip current;
    private int failures;
    private boolean closing, released;

    AerialScreensaver(Activity a, boolean want4k, Runnable onClosed) {
        super(a);
        act = a;
        this.want4k = want4k;
        this.onClosed = onClosed;
        setBackgroundColor(0xFF000000);
        setClickable(true);

        // SurfaceView vai direto para o plano de vídeo da TV (sem cópia pela GPU): imagem limpa e mais leve.
        video = new SurfaceView(a);
        video.getHolder().addCallback(this);
        addView(video, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        cover = new View(a);
        cover.setBackgroundColor(0xFF000000);
        addView(cover, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Leve escurecimento na base para o texto continuar legível sobre céu claro.
        View shade = new View(a);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0x8C000000, 0x00000000}));
        addView(shade, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(200), Gravity.BOTTOM));

        int m = Ui.dp(MainActivity.MARGIN);

        // Card de hora/data no canto superior direito (o mesmo relógio da barra superior).
        clock = new TopBar(a);
        LayoutParams cp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        cp.topMargin = Ui.dp(30);
        cp.rightMargin = m;
        addView(clock, cp);

        // Pílula com o nome do local, canto inferior esquerdo.
        place = Ui.text(a, "", 16, Ui.WHITE, Ui.MED);
        place.setBackground(Ui.glass(0x2EFFFFFF, 0x33FFFFFF, 999));
        place.setPadding(Ui.dp(20), Ui.dp(10), Ui.dp(20), Ui.dp(10));
        place.setAlpha(0f);
        LayoutParams pp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        pp.leftMargin = m;
        pp.bottomMargin = Ui.dp(40);
        addView(place, pp);

        hint = Ui.text(a, "Pressione qualquer botão para voltar", 15, Ui.TEXT2, Ui.REG);
        LayoutParams hp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hp.bottomMargin = Ui.dp(46);
        addView(hint, hp);
    }

    /** Coloca a proteção sobre a tela inicial com fade-in e mantém a tela ligada enquanto ela existir. */
    void show(FrameLayout root) {
        setAlpha(0f);
        root.addView(this, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        act.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        clock.start();
        animate().alpha(1f).setDuration(FADE_IN_MS).setInterpolator(Ui.OUT).start();
        hint.postDelayed(() -> hint.animate().alpha(0f).setDuration(600).start(), HINT_MS);

        Context app = act.getApplicationContext();
        Bg.run(() -> {
            List<Clip> l = load(app);
            if (!l.isEmpty() && !probed) {
                // Testa uma vez se a TV consegue baixar do servidor da Apple por HTTPS; se não, usa HTTP.
                String u = l.get(0).url(false);
                if (!reachable(u)) useHttp = reachable(toHttp(u));
                probed = true;
                Log.i(TAG, "protocolo dos vídeos: " + (useHttp ? "http" : "https"));
            }
            Bg.ui(() -> {
                if (released) return;
                clips = l;
                if (surface != null) next();
            });
        });
    }

    /** Fecha com fade-out. Se {@code animate} for falso (onPause/Home), fecha na hora. */
    void close(boolean animate) {
        if (closing) return;
        closing = true;
        stopPlayer();
        act.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        clock.stop();
        if (!animate) {
            finish();
            return;
        }
        animate().cancel();
        animate().alpha(0f).setDuration(FADE_OUT_MS).setInterpolator(Ui.OUT).withEndAction(this::finish).start();
    }

    private void finish() {
        released = true;
        if (getParent() instanceof FrameLayout) ((FrameLayout) getParent()).removeView(this);
        if (onClosed != null) onClosed.run();
    }

    // ------------------------------------------------------------------ reprodução

    private void next() {
        removeCallbacks(timeout);
        if (closing || surface == null || clips.isEmpty()) return;
        releasePlayer();
        if (failures >= clips.size() * 2) {
            // Sem rede ou nenhum vídeo toca: fica só a tela escura com relógio; tenta de novo em 1 min.
            failures = 0;
            postDelayed(timeout, 60000);
            return;
        }
        Clip c = clips.get(rnd.nextInt(clips.size()));
        if (clips.size() > 1 && c == current) c = clips.get((clips.indexOf(c) + 1) % clips.size());
        current = c;
        // Com 4K ligado, depois de uma falha a próxima tentativa usa 1080p H.264.
        String url = failures % 2 == 1 && want4k && c.h264 != null ? c.h264 : c.url(want4k);
        if (useHttp) url = toHttp(url);
        if (url == null) {
            failures++;
            post(this::next);
            return;
        }
        Log.i(TAG, "tocando [" + c.label + "] " + url);
        final Clip clip = c;
        MediaPlayer p = new MediaPlayer();
        mp = p;
        try {
            p.setDisplay(video.getHolder());
            p.setVolume(0f, 0f);
            p.setScreenOnWhilePlaying(false);
            p.setOnPreparedListener(x -> {
                if (x != mp) return;
                removeCallbacks(timeout);
                Log.i(TAG, "pronto: " + x.getVideoWidth() + "x" + x.getVideoHeight());
                failures = 0;
                x.setVolume(0f, 0f);
                x.start();
                showPlace(clip.label);
                cover.animate().alpha(0f).setDuration(FADE_IN_MS).setInterpolator(Ui.OUT).start();
            });
            p.setOnCompletionListener(x -> {
                if (x != mp) return;
                cover.animate().alpha(1f).setDuration(FADE_OUT_MS).withEndAction(this::next).start();
            });
            p.setOnErrorListener((x, what, extra) -> {
                Log.w(TAG, "erro do player what=" + what + " extra=" + extra);
                if (x == mp) {
                    failures++;
                    post(this::next); // falha: pula em silêncio para outro vídeo
                }
                return true;
            });
            p.setDataSource(url);
            p.prepareAsync();
            postDelayed(timeout, PREPARE_TIMEOUT_MS);
        } catch (Exception e) {
            Log.w(TAG, "falha ao abrir o vídeo", e);
            failures++;
            post(this::next);
        }
    }

    private void onTimeout() {
        if (mp != null) {
            Log.w(TAG, "tempo esgotado carregando o vídeo");
            failures++;
        }
        next();
    }

    private void showPlace(String label) {
        if (label == null || label.isEmpty()) {
            place.animate().alpha(0f).setDuration(300).start();
            return;
        }
        place.setText(label);
        place.animate().alpha(1f).setDuration(FADE_IN_MS).setInterpolator(Ui.OUT).start();
    }

    private void releasePlayer() {
        MediaPlayer p = mp;
        mp = null;
        if (p == null) return;
        try {
            p.reset();
        } catch (RuntimeException ignored) {
            // estado inválido: release resolve
        }
        p.release();
        cover.animate().cancel();
        cover.setAlpha(1f);
    }

    private void stopPlayer() {
        removeCallbacks(timeout);
        releasePlayer();
        surface = null;
    }

    @Override
    public void surfaceCreated(SurfaceHolder h) {
        if (closing) return;
        surface = h.getSurface();
        if (!clips.isEmpty()) next();
    }

    @Override
    public void surfaceChanged(SurfaceHolder h, int format, int w, int hgt) {}

    @Override
    public void surfaceDestroyed(SurfaceHolder h) {
        stopPlayer();
    }

    // ------------------------------------------------------------------ lista de vídeos

    /** Lê o cache (atualizando do feed se tiver mais de 7 dias); sem cache e sem rede, usa a lista embutida. */
    static List<Clip> load(Context c) {
        File f = new File(c.getFilesDir(), "aerial.json");
        List<Clip> l = null;
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > FEED_MAX_AGE) {
            try {
                String json = fetch(FEED);
                l = parse(json);
                if (!l.isEmpty()) {
                    File tmp = new File(f.getPath() + ".tmp");
                    try (FileOutputStream out = new FileOutputStream(tmp)) {
                        out.write(json.getBytes("UTF-8"));
                    }
                    if (!tmp.renameTo(f)) tmp.delete();
                }
            } catch (Exception e) {
                Log.w(TAG, "feed indisponível: " + e);
                l = null;
            }
        }
        if ((l == null || l.isEmpty()) && f.exists()) {
            try {
                l = parse(read(f));
            } catch (Exception ignored) {
                l = null;
            }
        }
        if (l == null || l.isEmpty()) {
            Log.i(TAG, "usando a lista embutida");
            l = fallback();
        }
        Log.i(TAG, l.size() + " vídeos na lista");
        return l;
    }

    static String toHttp(String u) {
        return u != null && u.startsWith("https://") ? "http://" + u.substring(8) : u;
    }

    /** Pede só os 2 primeiros bytes do vídeo e registra o motivo exato de uma falha. */
    static boolean reachable(String url) {
        if (url == null) return false;
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("Range", "bytes=0-1");
            int code = c.getResponseCode();
            Log.i(TAG, "teste " + url.substring(0, url.indexOf(':')) + ": HTTP " + code);
            return code == 200 || code == 206;
        } catch (Exception e) {
            Log.w(TAG, "teste " + url.substring(0, url.indexOf(':')) + " falhou: " + e);
            if (e instanceof javax.net.ssl.SSLException) logChain(url);
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Só para diagnóstico: lê a cadeia de certificados do servidor (sem baixar nada) e registra no log. */
    private static void logChain(String url) {
        javax.net.ssl.HttpsURLConnection c = null;
        try {
            javax.net.ssl.TrustManager[] peek = {new javax.net.ssl.X509TrustManager() {
                public void checkClientTrusted(java.security.cert.X509Certificate[] ch, String a) {}
                public void checkServerTrusted(java.security.cert.X509Certificate[] ch, String a) {}
                public java.security.cert.X509Certificate[] getAcceptedIssuers() { return new java.security.cert.X509Certificate[0]; }
            }};
            javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
            ctx.init(null, peek, null);
            c = (javax.net.ssl.HttpsURLConnection) new URL(url).openConnection();
            c.setSSLSocketFactory(ctx.getSocketFactory());
            c.setRequestMethod("HEAD");
            c.setConnectTimeout(8000);
            c.connect();
            for (java.security.cert.Certificate cert : c.getServerCertificates()) {
                java.security.cert.X509Certificate x = (java.security.cert.X509Certificate) cert;
                Log.i(TAG, "cadeia: " + x.getSubjectX500Principal().getName() + " <- " + x.getIssuerX500Principal().getName());
            }
        } catch (Exception e) {
            Log.w(TAG, "não foi possível ler a cadeia: " + e);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static List<Clip> fallback() {
        List<Clip> l = new ArrayList<>();
        for (String[] e : FALLBACK) {
            l.add(new Clip(e[0], HEVC + e[1] + "_SDR_2K_HEVC.mov", AVC + e[1] + "_SDR_2K_AVC.mov",
                    HEVC + e[1] + "_SDR_4K_HEVC.mov"));
        }
        return l;
    }

    static List<Clip> parse(String json) throws Exception {
        List<Clip> l = new ArrayList<>();
        JSONArray a = new JSONObject(json).optJSONArray("assets");
        if (a == null) return l;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null || !o.optBoolean("includeInShuffle", true)) continue;
            String hd = sdr(o.optString("url-1080-SDR", null));
            String h264 = sdr(o.optString("url-1080-H264", null));
            String uhd = sdr(o.optString("url-4K-SDR", null));
            if (hd == null && h264 == null && uhd == null) continue;
            String label = o.optString("accessibilityLabel", "");
            if (label.isEmpty()) label = o.optString("title", "");
            l.add(new Clip(label, hd, h264, uhd));
        }
        return l;
    }

    /** Aceita só URLs https SDR; descarta HDR e Dolby Vision. */
    private static String sdr(String u) {
        if (u == null || !u.startsWith("https://")) return null;
        String up = u.toUpperCase();
        if (up.contains("HDR") || up.contains("_DV") || up.contains("DOLBY")) return null;
        return u;
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection c = null;
        for (int hop = 0; hop < 5; hop++) {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setInstanceFollowRedirects(false);
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new Exception("redirect sem destino");
                url = new URL(new URL(url), loc).toString();
                if (!url.startsWith("https://")) throw new Exception("redirect inseguro");
                continue;
            }
            if (code != 200) throw new Exception("HTTP " + code);
            try (InputStream in = c.getInputStream()) {
                return readAll(in, 4 << 20);
            } finally {
                c.disconnect();
            }
        }
        throw new Exception("redirects demais");
    }

    private static String read(File f) throws Exception {
        try (InputStream in = new FileInputStream(f)) {
            return readAll(in, 4 << 20);
        }
    }

    private static String readAll(InputStream in, int max) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) {
            out.write(b, 0, n);
            if (out.size() > max) throw new Exception("feed grande demais");
        }
        return out.toString("UTF-8");
    }
}
