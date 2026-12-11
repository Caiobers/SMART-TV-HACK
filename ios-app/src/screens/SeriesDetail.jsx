import React, { useEffect, useMemo, useState } from 'react';
import { Art, Pill } from '../components/ui.jsx';
import { playEpisode } from '../lib/actions.js';
import { isFinished } from '../lib/store.js';

/** Página da série: temporadas e episódios (get_series_info), com progresso por episódio. */
export default function SeriesDetail({ ctx, item, onClose }) {
  const [data, setData] = useState(null);
  const [err, setErr] = useState('');
  const [season, setSeason] = useState(null);
  useEffect(() => {
    let alive = true;
    ctx.api
      .seriesInfo(item.id)
      .then((o) => alive && setData(o || {}))
      .catch((e) => alive && setErr(e.message));
    return () => {
      alive = false;
    };
  }, [item.id]);

  const seasons = useMemo(() => {
    const eps = (data && data.episodes) || {};
    return Object.keys(eps)
      .sort((a, b) => Number(a) - Number(b))
      .map((s) => ({
        n: s,
        eps: (Array.isArray(eps[s]) ? eps[s] : Object.values(eps[s])).map((e) => ({
          id: String(e.id),
          title: e.title || '',
          season: Number(e.season || s),
          episode: Number(e.episode_num) || 0,
          ext: e.container_extension || 'mp4',
          img: (e.info && e.info.movie_image) || '',
          plot: (e.info && e.info.plot) || '',
          dur: (e.info && e.info.duration) || '',
        })),
      }));
  }, [data]);

  const h = ctx.pdata.history['series:' + item.id];
  useEffect(() => {
    if (seasons.length && season == null) setSeason(h && h.season ? String(h.season) : seasons[0].n);
  }, [seasons]);

  const info = (data && data.info) || {};
  const back = (Array.isArray(info.backdrop_path) && info.backdrop_path[0]) || item.backdrop || info.cover;
  const cur = seasons.find((s) => s.n === season);
  const r = ctx.pdata.ratings['series:' + item.id] || 0;

  const resumeEp = h && seasons.flatMap((s) => s.eps).find((e) => e.id === h.epId);

  return (
    <div className="detail">
      <Art src={back || item.img} name={item.name} className="detail-bg" showName={false} />
      <div className="detail-shade" />
      <button className="pill detail-close" onClick={onClose}>
        ‹ Voltar
      </button>
      <div className="detail-body col">
        <div className="detail-top">
          <Art src={item.img} name={item.name} className="detail-poster" />
          <div className="detail-info">
            <div className="eyebrow">Série</div>
            <h1>{item.name}</h1>
            <div className="muted">{[info.releaseDate && info.releaseDate.slice(0, 4), info.genre].filter(Boolean).join(' · ')}</div>
            <p className="synopsis">{data ? info.plot || item.plot || 'Sem sinopse.' : err || 'Carregando…'}</p>
            <div className="row-gap wrap">
              {resumeEp && (
                <button className="pill primary big" onClick={() => playEpisode(ctx, item, resumeEp, isFinished(h) ? 0 : h.pos)}>
                  ▶ Continuar {h.epLabel}
                </button>
              )}
              {!resumeEp && seasons[0] && seasons[0].eps[0] && (
                <button className="pill primary big" onClick={() => playEpisode(ctx, item, seasons[0].eps[0])}>
                  ▶ Assistir T{seasons[0].eps[0].season}E{seasons[0].eps[0].episode}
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
          </div>
        </div>
        {seasons.length > 0 && (
          <div className="row-gap scroll-x">
            {seasons.map((s) => (
              <Pill key={s.n} on={s.n === season} onClick={() => setSeason(s.n)}>
                Temporada {s.n}
              </Pill>
            ))}
          </div>
        )}
        <div className="eps">
          {cur &&
            cur.eps.map((e) => {
              const eh = ctx.pdata.history['ep:' + e.id];
              const p = eh && eh.dur ? eh.pos / eh.dur : 0;
              return (
                <button key={e.id} className="ep" onClick={() => playEpisode(ctx, item, e, eh && !isFinished(eh) ? eh.pos : 0)}>
                  <div className="ep-thumb">
                    <Art src={e.img || item.img} name={`E${e.episode}`} />
                    {p > 0 && (
                      <div className="track thin abs">
                        <div className="bar" style={{ width: `${p * 100}%` }} />
                      </div>
                    )}
                  </div>
                  <div className="ep-text">
                    <div className="ep-title">
                      {e.episode}. {e.title.replace(item.name, '').replace(/^[\s\-–:]+/, '') || `Episódio ${e.episode}`}
                    </div>
                    <div className="muted small">
                      {e.dur} {eh && isFinished(eh) ? '· ✓ assistido' : ''}
                    </div>
                    {e.plot && <div className="ep-plot muted small">{e.plot}</div>}
                  </div>
                </button>
              );
            })}
        </div>
      </div>
    </div>
  );
}
