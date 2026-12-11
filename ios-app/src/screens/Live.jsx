import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Art, Grid } from '../components/ui.jsx';
import { playLive } from '../lib/actions.js';

// EPG curto (agora/depois) por canal, buscado só quando a linha aparece na tela.
const epgCache = new Map();
const EPG_TTL = 10 * 60 * 1000;

function useEpg(api, id, visible) {
  const [epg, setEpg] = useState(() => epgCache.get(id)?.list || null);
  useEffect(() => {
    if (!visible) return;
    const c = epgCache.get(id);
    if (c && Date.now() - c.at < EPG_TTL) return setEpg(c.list);
    let alive = true;
    api
      .shortEpg(id, 2)
      .then((list) => {
        epgCache.set(id, { at: Date.now(), list });
        if (alive) setEpg(list);
      })
      .catch(() => epgCache.set(id, { at: Date.now(), list: [] }));
    return () => {
      alive = false;
    };
  }, [api, id, visible]);
  return epg;
}

const hm = (s) => new Date(s * 1000).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });

function Channel({ ctx, ch, fav }) {
  const ref = useRef(null);
  const [vis, setVis] = useState(false);
  useEffect(() => {
    const io = new IntersectionObserver((es) => es[0].isIntersecting && setVis(true), { rootMargin: '200px' });
    io.observe(ref.current);
    return () => io.disconnect();
  }, []);
  const epg = useEpg(ctx.api, ch.id, vis);
  const now = Date.now() / 1000;
  const cur = epg && epg.find((p) => p.start <= now && p.end > now);
  const nxt = epg && epg.find((p) => p.start > now);
  const prog = cur ? (now - cur.start) / (cur.end - cur.start) : 0;
  return (
    <div className="chan" ref={ref}>
      <button className="chan-main" onClick={() => playLive(ctx, ch)}>
        <Art src={ch.img} name={ch.name} className="chan-logo contain" showName={false} />
        <div className="chan-text">
          <div className="chan-name">
            {ch.num > 0 && <span className="num">{ch.num}</span>}
            {ch.name}
          </div>
          {cur ? (
            <>
              <div className="chan-now">
                {cur.title} <span className="muted">· até {hm(cur.end)}</span>
              </div>
              <div className="track thin">
                <div className="bar" style={{ width: `${prog * 100}%` }} />
              </div>
              {nxt && <div className="chan-next muted">Depois: {nxt.title}</div>}
            </>
          ) : (
            <div className="chan-now muted">{epg ? 'Sem guia de programação' : ' '}</div>
          )}
        </div>
      </button>
      <button className={'star' + (fav ? ' on' : '')} onClick={() => ctx.toggleFav(ch)} aria-label="Favoritar">
        {fav ? '★' : '☆'}
      </button>
    </div>
  );
}

export default function Live({ ctx }) {
  const { cat, pdata } = ctx;
  const [sel, setSel] = useState(pdata.favs.length ? '__fav' : '__all');
  const [q, setQ] = useState('');
  const favSet = useMemo(() => new Set(pdata.favs), [pdata.favs]);
  const counts = useMemo(() => {
    const m = new Map();
    for (const it of cat.live) m.set(it.cat, (m.get(it.cat) || 0) + 1);
    return m;
  }, [cat]);
  const items = useMemo(() => {
    let l;
    if (sel === '__fav') l = pdata.favs.map((id) => cat.byKey.get('live:' + id)).filter(Boolean);
    else if (sel === '__all') l = cat.live;
    else l = cat.live.filter((x) => x.cat === sel);
    return l;
  }, [cat, sel, pdata.favs]);
  const shown = cat.cats.live.filter((c) => counts.get(c.id) && (!q || c.name.toLowerCase().includes(q.toLowerCase())));

  return (
    <div className="page split">
      <aside className="cats glass">
        <input className="field" placeholder="Buscar categoria" value={q} onChange={(e) => setQ(e.target.value)} />
        <div className="cat-list">
          {!q && (
            <>
              <button className={'cat' + (sel === '__fav' ? ' on' : '')} onClick={() => setSel('__fav')}>
                ★ Favoritos <span>{pdata.favs.length}</span>
              </button>
              <button className={'cat' + (sel === '__all' ? ' on' : '')} onClick={() => setSel('__all')}>
                Todos os canais <span>{cat.live.length}</span>
              </button>
            </>
          )}
          {shown.map((c) => (
            <button key={c.id} className={'cat' + (sel === c.id ? ' on' : '')} onClick={() => setSel(c.id)}>
              {c.name} <span>{counts.get(c.id)}</span>
            </button>
          ))}
        </div>
      </aside>
      <section className="split-main">
        <Grid
          items={items}
          page={40}
          className="chan-list"
          render={(ch) => <Channel key={ch.id} ctx={ctx} ch={ch} fav={favSet.has(ch.id)} />}
        />
        {!items.length && (
          <div className="center-msg">{sel === '__fav' ? 'Toque na ☆ de um canal para favoritar.' : 'Nenhum canal aqui.'}</div>
        )}
      </section>
    </div>
  );
}
