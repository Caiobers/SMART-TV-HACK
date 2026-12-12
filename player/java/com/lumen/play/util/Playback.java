package com.lumen.play.util;

import android.content.Context;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory;

import com.lumen.play.data.Store;

import java.util.Locale;

/** Criação do ExoPlayer e das fontes (HLS ou MPEG-TS de IPTV), igual para o player e a prévia da TV ao Vivo. */
public final class Playback {
    private Playback() {}

    /** small = prévia: buffer menor (menos RAM, começa mais rápido). */
    public static ExoPlayer create(Context c, boolean small) {
        DefaultLoadControl load = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(small ? 4000 : 12000, small ? 10000 : 30000, small ? 1000 : 1500, small ? 2000 : 3000)
                .build();
        DefaultRenderersFactory rf = new DefaultRenderersFactory(c).setEnableDecoderFallback(true);
        // release() espera até 1,5 s o player soltar decodificadores e conexão (IPTV lento travava no padrão de 0,5 s).
        return new ExoPlayer.Builder(c, rf).setLoadControl(load).setReleaseTimeoutMs(1500).build();
    }

    public static DefaultHttpDataSource.Factory http(Context c) {
        return new DefaultHttpDataSource.Factory()
                .setUserAgent(Store.ua(c))
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(12000)
                .setReadTimeoutMs(20000);
    }

    /** Fonte http com o nome do servidor no cabeçalho Host (quando o endereço foi trocado pelo IP do DNS seguro). */
    public static DefaultHttpDataSource.Factory httpWithHost(Context c, String host) {
        DefaultHttpDataSource.Factory f = http(c);
        java.util.Map<String, String> h = new java.util.HashMap<>();
        h.put("Host", host);
        f.setDefaultRequestProperties(h);
        return f;
    }

    public static MediaSource source(DefaultHttpDataSource.Factory http, String url, boolean hls) {
        MediaItem item = new MediaItem.Builder().setUri(Uri.parse(url))
                .setMimeType(hls ? MimeTypes.APPLICATION_M3U8 : null).build();
        if (hls) return new HlsMediaSource.Factory(http).setAllowChunklessPreparation(true).createMediaSource(item);
        // MPEG-TS de IPTV: aceita quadros-chave não-IDR e detecta unidades de acesso (abre mais rápido).
        DefaultExtractorsFactory ex = new DefaultExtractorsFactory()
                .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES
                        | DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS)
                .setConstantBitrateSeekingEnabled(true);
        return new ProgressiveMediaSource.Factory(http, ex).createMediaSource(item);
    }

    public static boolean looksHls(String url) {
        String u = url.toLowerCase(Locale.ROOT);
        return u.contains(".m3u8") || u.contains("m3u8") || u.contains("/hls/");
    }
}
