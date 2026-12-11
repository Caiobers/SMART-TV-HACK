import React, { useDeferredValue, useMemo, useState } from 'react';
import { Card, Shelf } from '../components/ui.jsx';
import { playLive } from '../lib/actions.js';

const norm = (s) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();

export default function Search({ ctx }) {
  const { cat } = ctx;
  const [q, setQ] = useState('');
  const dq = useDeferredValue(q);
  const res = useMemo(() => {
    const t = norm(dq.trim());
    if (t.length < 2) return null;
    const f = (arr) => arr.filter((x) => norm(x.name).includes(t)).slice(0, 60);
    return { movie: f(cat.movie), series: f(cat.series), live: f(cat.live) };
  }, [dq, cat]);
  return (
    <div className="page">
      <input
        className="field big"
        placeholder="Filmes, séries e canais"
        value={q}
        onChange={(e) => setQ(e.target.value)}
        autoFocus
        autoCorrect="off"
        enterKeyHint="search"
      />
      {res && !res.movie.length && !res.series.length && !res.live.length && <div className="center-msg">Nada encontrado.</div>}
      {res && res.movie.length > 0 && (
        <Shelf title="Filmes">{res.movie.map((m) => <Card key={m.id} item={m} onClick={ctx.open} />)}</Shelf>
      )}
      {res && res.series.length > 0 && (
        <Shelf title="Séries">{res.series.map((m) => <Card key={m.id} item={m} onClick={ctx.open} />)}</Shelf>
      )}
      {res && res.live.length > 0 && (
        <Shelf title="Canais">{res.live.map((c) => <Card key={c.id} item={c} shape="square" onClick={() => playLive(ctx, c)} />)}</Shelf>
      )}
    </div>
  );
}
