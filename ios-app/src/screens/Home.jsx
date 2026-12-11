import React, { useEffect, useMemo, useState } from 'react';
import { Art, Card, EmptyCard, Shelf } from '../components/ui.jsx';
import { historyLists, playLive, resume } from '../lib/actions.js';
import { fmtLeft } from '../lib/store.js';

/** Início: Top Shelf (destaque) + fileiras, na mesma ordem do Holos TV do Android. */
export default function Home({ ctx }) {
  const { cat, pdata } = ctx;
  const recentMovies = useMemo(() => [...cat.movie].sort((a, b) => b.added - a.added).slice(0, 30), [cat]);
  const recentSeries = useMemo(() => [...cat.series].sort((a, b) => b.added - a.added).slice(0, 30), [cat]);
  const hero = recentMovies.slice(0, 10);
  const [i, setI] = useState(0);
  useEffect(() => {
    if (hero.length < 2) return;
    const t = setInterval(() => setI((x) => (x + 1) % hero.length), 8000);
    return () => clearInterval(t);
  }, [hero.length]);

  const { cont, done } = historyLists(pdata);
  const mine = pdata.myList.map((k) => cat.byKey.get(k)).filter(Boolean);
  const myMovies = mine.filter((x) => x.type === 'movie');
  const mySeries = mine.filter((x) => x.type === 'series');
  const favs = pdata.favs.map((id) => cat.byKey.get('live:' + id)).filter(Boolean);
  const h = hero[i];

  return (
    <div className="page home">
      {h && (
        <section className="hero">
          <Art src={h.img} name={h.name} className="hero-bg" showName={false} />
          <div className="hero-shade" />
          <div className="hero-info">
            <div className="eyebrow">Adicionado recentemente</div>
            <h1 className="hero-title">{h.name}</h1>
            <div className="row-gap">
              <button className="pill primary big" onClick={() => ctx.open(h)}>
                ▶ Assistir
              </button>
              <button className="pill big" onClick={() => ctx.toggleList(h)}>
                {ctx.inList(h) ? '✓ Minha Lista' : '+ Minha Lista'}
              </button>
            </div>
            <div className="dots">
              {hero.map((_, k) => (
                <button key={k} className={'dot' + (k === i ? ' on' : '')} onClick={() => setI(k)} aria-label={`Destaque ${k + 1}`} />
              ))}
            </div>
          </div>
        </section>
      )}

      {cont.length > 0 && (
        <Shelf title="Continuar Assistindo">
          {cont.map((x) => (
            <Card
              key={x.key}
              item={x}
              shape="wide"
              progress={x.dur ? x.pos / x.dur : 0}
              badge={fmtLeft(x)}
              sub={x.epLabel}
              onClick={() => resume(ctx, x)}
              onLongPress={() => confirm(`Remover "${x.name}" do Continuar Assistindo?`) && ctx.forget(x.key)}
            />
          ))}
        </Shelf>
      )}

      {favs.length > 0 && (
        <Shelf title="Canais Favoritos">
          {favs.map((c) => (
            <Card key={c.id} item={c} shape="square" onClick={() => playLive(ctx, c)} />
          ))}
        </Shelf>
      )}

      <Shelf title="Minhas Séries">
        {mySeries.length ? (
          mySeries.map((s) => <Card key={s.id} item={s} onClick={ctx.open} />)
        ) : (
          <EmptyCard title="Adicionar séries" hint="Use + Minha Lista na página do título" onClick={() => ctx.setTab('Séries')} />
        )}
      </Shelf>

      <Shelf title="Meus Filmes">
        {myMovies.length ? (
          myMovies.map((m) => <Card key={m.id} item={m} onClick={ctx.open} />)
        ) : (
          <EmptyCard title="Adicionar filmes" hint="Use + Minha Lista na página do título" onClick={() => ctx.setTab('Filmes')} />
        )}
      </Shelf>

      <Shelf title="Filmes Adicionados Recentemente">
        {recentMovies.map((m) => (
          <Card key={m.id} item={m} onClick={ctx.open} />
        ))}
      </Shelf>

      <Shelf title="Séries Adicionadas Recentemente">
        {recentSeries.map((s) => (
          <Card key={s.id} item={s} onClick={ctx.open} />
        ))}
      </Shelf>

      {done.length > 0 && (
        <Shelf title="Já Assistidos">
          {done.map((x) => {
            const it = cat.byKey.get(x.key) || x;
            return <Card key={x.key} item={it} onClick={() => ctx.open(it)} />;
          })}
        </Shelf>
      )}
    </div>
  );
}
