package com.lumen.play.screens;

import android.content.Context;
import android.view.TextureView;
import android.view.View;

import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;

import com.lumen.play.util.Playback;

/**
 * Prévia ao vivo no painel da TV ao Vivo: o canal sob o seletor começa a tocar depois de
 * uma pausa curta (para não abrir conexão a cada seta). Um só player, liberado ao sair da aba
 * ou ao abrir a tela cheia (o plano do provedor limita as telas simultâneas).
 */
final class LivePreview {
    /** Pausa curta antes de conectar: troca quase na hora, sem abrir conexão a cada seta segurada. */
    private static final long DWELL_MS = 250;

    private final Context c;
    private final TextureView video;
    private final View cover;
    private ExoPlayer player;
    private DefaultHttpDataSource.Factory http;
    private String url;
    private boolean triedHls;
    private final Runnable startTask = this::startNow;

    LivePreview(Context c, TextureView video, View cover) {
        this.c = c;
        this.video = video;
        this.cover = cover;
    }

    /** Canal novo sob o seletor: some com o vídeo anterior e agenda o novo. */
    void select(String streamUrl) {
        video.removeCallbacks(startTask);
        if (streamUrl != null && streamUrl.equals(url) && player != null && player.isPlaying()) return; // já é este
        url = streamUrl;
        if (url == null || url.isEmpty()) {
            if (player != null) player.stop();
            showCover(true);
            return;
        }
        // O quadro do canal anterior fica na tela até o novo mostrar a primeira imagem (sem piscar preto).
        video.postDelayed(startTask, DWELL_MS);
    }

    private void startNow() {
        if (url == null) return;
        if (player == null) {
            player = Playback.create(c, true);
            http = Playback.http(c);
            player.setVideoTextureView(video);
            player.addListener(listener);
        }
        triedHls = Playback.looksHls(url);
        player.stop();
        player.setMediaSource(Playback.source(http, url, triedHls));
        player.prepare();
        player.setPlayWhenReady(true);
    }

    private final Player.Listener listener = new Player.Listener() {
        @Override
        public void onRenderedFirstFrame() { showCover(false); }

        @Override
        public void onVideoSizeChanged(VideoSize vs) {}

        @Override
        public void onPlayerError(PlaybackException e) {
            // TS que não abriu: tenta uma vez como HLS; senão fica só o logo.
            if (!triedHls && url != null && player != null) {
                triedHls = true;
                player.setMediaSource(Playback.source(http, url, true));
                player.prepare();
                player.setPlayWhenReady(true);
                return;
            }
            showCover(true);
        }
    };

    private void showCover(boolean on) {
        cover.animate().alpha(on ? 1f : 0f).setDuration(on ? 120 : 260).start();
    }

    /** Para e libera o decodificador e a conexão. */
    void release() {
        video.removeCallbacks(startTask);
        url = null;
        if (player != null) {
            player.removeListener(listener);
            player.release();
            player = null;
        }
        showCover(true);
    }
}
