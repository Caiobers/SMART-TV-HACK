import React, { useEffect, useState } from 'react';
import { Art } from '../components/ui.jsx';
import { playMovie } from '../lib/actions.js';
import { fmtLeft, isFinished } from '../lib/store.js';

/** Página do filme: sinopse (get_vod_info), Assistir/Continuar, Minha Lista e joinhas. */
export default function MovieDetail({ ctx, item, onClose }) {
  const [info, setInfo] = useState(null);
  useEffect(() => {
    let alive = true;
    ctx.api
      .vodInfo(item.id)
      .then((o) => alive && setInfo((o && o.info) || {}))
      .catch(() => alive && setInfo({}));
    return () => {
      alive = false;
    };
  }, [item.id]);
  const h = ctx.pdata.history['movie:' + item.id];
  const canResume = h && !isFinished(h) && h.pos > 30;
  const r = ctx.pdata.ratings['movie:' + item.id] || 0;
  const back = info && ((Array.isArray(info.backdrop_path) && info.backdrop_path[0]) || info.cover_big || info.movie_image);
  const year = info && (info.releasedate || info.release_date || '').slice(0, 4);
  const dur = info && info.duration;
  const meta = [year, info && info.genre, dur].filter(Boolean).join(' · ');

  return (
    <div className="detail">
      <Art src={back || item.img} name={item.name} className="detail-bg" showName={false} />
      <div className="detail-shade" />
      <button className="pill detail-close" onClick={onClose}>
        ‹ Voltar
      </button>
      <div className="detail-body">
        <Art src={item.img} name={item.name} className="detail-poster" />
        <div className="detail-info">
          <div className="eyebrow">Filme</div>
          <h1>{item.name}</h1>
          {meta && <div className="muted">{meta}</div>}
          <p className="synopsis">{info ? info.plot || info.description || 'Sem sinopse.' : 'Carregando…'}</p>
          {info && info.cast && <p className="muted small">Elenco: {info.cast}</p>}
          <div className="row-gap wrap">
            <button className="pill primary big" onClick={() => playMovie(ctx, { ...item, ext: (info && info.container_extension) || item.ext }, canResume ? h.pos : 0)}>
              ▶ {canResume ? 'Continuar' : 'Assistir'}
            </button>
            {canResume && (
              <button className="pill big" onClick={() => playMovie(ctx, item, 0)}>
                Do início
              </button>
            )}
            <button className="pill big" onClick={() => ctx.toggleList(item)}>
              {ctx.inList(item) ? '✓ Minha Lista' : '+ Minha Lista'}
            </button>
            <button className={'pill round' + (r === 1 ? ' on' : '')} onClick={() => ctx.rate(item, 1)} aria-label="Gostei">
              👍
            </button>
            <button className={'pill round' + (r === -1 ? ' on' : '')} onClick={() => ctx.rate(item, -1)} aria-label="Não gostei">
              👎
            </button>
          </div>
          {canResume && <div className="muted small">{fmtLeft(h)}</div>}
        </div>
      </div>
    </div>
  );
}
