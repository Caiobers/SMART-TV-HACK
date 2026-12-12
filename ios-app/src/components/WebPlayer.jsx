import React, { useEffect, useRef, useState } from 'react';
import { kindOf } from '../lib/player.js';
import { Icon } from './ui.jsx';

/**
 * Player web (fallback do player nativo, e o único no navegador do PC).
 * Para cada URL da lista tenta, nesta ordem:
 *  - .m3u8: HLS nativo do WebKit (iPhone/iPad sempre têm) -> senão hls.js (precisa de MediaSource
 *    ou ManagedMediaSource, que o iPhone só tem a partir do iOS 17.1 e nem sempre dentro de app).
 *  - .ts:   mpegts.js (também precisa de MediaSource/ManagedMediaSource). Sem ele, pula para a
 *    próxima URL (normalmente o mesmo canal em .m3u8) em vez de ficar com a tela preta.
 *  - arquivo (mp4/mov/m4v): <video src> direto.
 * Se nada tocar, mostra o motivo na tela.
 */
export default function WebPlayer({ sources, title, startAt = 0, live, onClose, idleMin = 0 }) {
  const video = useRef(null);
  const engine = useRef(null);
  const [idx, setIdx] = useState(0);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [mode, setMode] = useState('');
  const [attempt, setAttempt] = useState(0);
  // Barra de cima some em 4 s (como no Android); um toque mostra de novo.
  const [bar, setBar] = useState(true);
  const barT = useRef(0);
  const poke = () => {
    setBar(true);
    clearTimeout(barT.current);
    barT.current = setTimeout(() => setBar(false), 4000);
  };
  useEffect(() => {
    poke();
    return () => clearTimeout(barT.current);
  }, []);

  // "Tem alguém assistindo?": pausado por idleMin minutos pergunta; sem resposta em 5 min, fecha.
  const [idle, setIdle] = useState(false);
  useEffect(() => {
    const v = video.current;
    if (!v || !idleMin) return;
    let t = 0;
    const arm = () => {
      clearTimeout(t);
      t = setTimeout(() => setIdle(true), idleMin * 60000);
    };
    const disarm = () => {
      clearTimeout(t);
      setIdle(false);
    };
    v.addEventListener('pause', arm);
    v.addEventListener('play', disarm);
    return () => {
      clearTimeout(t);
      v.removeEventListener('pause', arm);
      v.removeEventListener('play', disarm);
    };
  }, [idleMin]);
  useEffect(() => {
    if (!idle) return;
    const t = setTimeout(() => close(), 5 * 60000);
    return () => clearTimeout(t);
  }, [idle]);

  useEffect(() => {
    const v = video.current;
    const url = sources[idx];
    if (!v || !url) return;
    let cancelled = false;
    setLoading(true);
    setError('');
    const next = (why) => {
      if (cancelled) return;
      if (idx + 1 < sources.length) setIdx(idx + 1);
      else {
        setLoading(false);
        setError(why || 'Não foi possível tocar este conteúdo.');
      }
    };
    const destroy = () => {
      if (engine.current) {
        try {
          engine.current.destroy();
        } catch {}
        engine.current = null;
      }
      v.removeAttribute('src');
      v.load();
    };

    const onErr = () => next('O vídeo não abriu (formato ou servidor).');
    const onPlaying = () => setLoading(false);
    const onEnded = () => !live && close(true);
    v.addEventListener('ended', onEnded);
    const onMeta = () => {
      if (startAt > 5 && !live && Number.isFinite(v.duration)) v.currentTime = startAt;
    };
    v.addEventListener('error', onErr);
    v.addEventListener('playing', onPlaying);
    v.addEventListener('loadedmetadata', onMeta);

    const mms = typeof window.ManagedMediaSource !== 'undefined';
    const kind = kindOf(url);

    (async () => {
      destroy();
      if (kind === 'hls' && v.canPlayType('application/vnd.apple.mpegurl')) {
        setMode('HLS nativo');
        v.src = url;
      } else if (kind === 'hls') {
        const { default: Hls } = await import('hls.js');
        if (cancelled) return;
        if (!Hls.isSupported()) return next('Este aparelho não tem suporte a HLS.');
        setMode('hls.js');
        if (mms) v.disableRemotePlayback = true; // exigido pelo ManagedMediaSource
        const hls = new Hls({ lowLatencyMode: false, backBufferLength: 30, startPosition: live ? -1 : startAt || -1 });
        engine.current = hls;
        hls.on(Hls.Events.ERROR, (_e, d) => {
          if (d.fatal) next('Falha no HLS: ' + (d.details || d.type));
        });
        hls.loadSource(url);
        hls.attachMedia(v);
      } else if (kind === 'ts') {
        const mod = await import('mpegts.js');
        const mpegts = mod.default || mod;
        if (cancelled) return;
        const f = mpegts.getFeatureList();
        if (!f.mseLivePlayback) return next('MPEG-TS precisa de MediaSource, que este iOS não oferece.');
        setMode('mpegts.js');
        if (mms) v.disableRemotePlayback = true;
        const p = mpegts.createPlayer(
          { type: 'mpegts', isLive: !!live, url },
          { enableWorker: false, lazyLoad: false, liveBufferLatencyChasing: true, autoCleanupSourceBuffer: true },
        );
        engine.current = p;
        p.on(mpegts.Events.ERROR, (t, d) => next(`Falha no MPEG-TS: ${t} ${d || ''}`));
        p.attachMediaElement(v);
        p.load();
      } else {
        setMode('arquivo');
        v.src = url;
      }
      v.play().catch(() => {});
    })();

    return () => {
      cancelled = true;
      v.removeEventListener('error', onErr);
      v.removeEventListener('playing', onPlaying);
      v.removeEventListener('loadedmetadata', onMeta);
      v.removeEventListener('ended', onEnded);
      destroy();
    };
  }, [idx, attempt, sources, live, startAt]);

  const closed = useRef(false);
  function close(ended = false) {
    if (closed.current) return;
    closed.current = true;
    const v = video.current;
    const pos = v ? v.currentTime || 0 : 0;
    const dur = v && Number.isFinite(v.duration) ? v.duration : 0;
    onClose({ position: pos, duration: dur, ended: ended === true });
  }

  const pip = async () => {
    const v = video.current;
    if (!v) return;
    try {
      if (document.pictureInPictureElement) await document.exitPictureInPicture();
      else if (v.requestPictureInPicture) await v.requestPictureInPicture();
      else if (v.webkitSetPresentationMode) v.webkitSetPresentationMode('picture-in-picture');
    } catch {}
  };

  return (
    <div className="player" onPointerDown={poke}>
      <video ref={video} playsInline autoPlay controls x-webkit-airplay="allow" autopictureinpicture="" />
      <div className={'player-top' + (bar || error ? '' : ' hidden')}>
        <button className="round-glass" onClick={() => close()} aria-label="Fechar">
          <Icon name="xmark" size={20} />
        </button>
        <div className="player-title">
          {title}
          {live && <span className="live-dot">AO VIVO</span>}
        </div>
        <button className="round-glass" onClick={pip} aria-label="Picture in Picture">
          <Icon name="pip" size={20} />
        </button>
      </div>
      {idle && (
        <div className="player-msg idle">
          <h2>Tem alguém assistindo?</h2>
          <p className="muted small">Sem resposta em 5 minutos, o vídeo fecha.</p>
          <div className="row-gap">
            <button className="pill primary" onClick={() => {
                setIdle(false);
                video.current && video.current.play().catch(() => {});
              }}>
              Continuar assistindo
            </button>
            <button className="pill" onClick={() => close()}>
              Fechar
            </button>
          </div>
        </div>
      )}
      {loading && !error && <div className="player-msg">Carregando… {mode && <small>({mode})</small>}</div>}
      {error && (
        <div className="player-msg err">
          {error}
          <button className="pill" onClick={() => {
              setIdx(0);
              setAttempt((a) => a + 1);
            }}>
            Tentar de novo
          </button>
        </div>
      )}
    </div>
  );
}
