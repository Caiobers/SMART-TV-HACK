import React, { useEffect, useMemo, useState } from 'react';
import { Art, Card, ChannelCard, EmptyCard, Icon, RoundButton, SeeAll, Shelf, dialog } from '../components/ui.jsx';
import { byRecent, historyLists, playLive, recentChannels, resume } from '../lib/actions.js';
import { fmtLeft } from '../lib/store.js';
import { isReleaseCat } from '../lib/xtream.js';
import CategoryPicker from './CategoryPicker.jsx';

/**
 * Início, na ordem do Holos TV do Android (HomeScreen.java): destaque (Minha Lista + Lançamentos),
 * Continuar Assistindo, Minhas Séries, Meus Filmes, adicionados recentemente, categorias fixadas (★),
 * Adicionar categoria, Canais Favoritos e Canais Assistidos Recentemente.
 */
export default function Home({ ctx }) {
  const { cat, pdata } = ctx;
  const [picker, setPicker] = useState(false);
  const recentMovies = useMemo(() => [...cat.movie].sort(byRecent).slice(0, 20), [cat]);
  const recentSeries = useMemo(() => [...cat.series].sort(byRecent).slice(0, 20), [cat]);
  const mine = pdata.myList.map((k) => cat.byKey.get(k)).filter(Boolean).map(ctx.withArt);
  const myMovies = mine.filter((x) => x.type === 'movie');
  const mySeries = mine.filter((x) => x.type === 'series');
  const removeList = async (it) => (await dialog.confirm(`Remover ${it.name} da Minha Lista?`, { ok: 'Remover', danger: true })) && ctx.toggleList(it);

  const hero = useMemo(() => {
    const relCats = new Set(cat.cats.movie.filter((c) => isReleaseCat(c.name)).map((c) => c.id));
    let rel = cat.movie.filter((m) => relCats.has(m.cat)).sort(byRecent).slice(0, 8);
    if (!rel.length) rel = recentMovies;
    const out = [];
    const seen = new Set();
    const push = (m) => !seen.has(m.type + m.id) && seen.add(m.type + m.id) && out.push(m);
    myMovies.slice(0, 5).forEach(push);
    mySeries.slice(0, 3).forEach(push);
    for (const m of rel) if (out.length < 12) push(m);
    return out;
  }, [cat, pdata.myList, pdata.art]);

  const [i, setI] = useState(0);
  useEffect(() => {
    if (i >= hero.length) setI(0);
    if (hero.length < 2) return;
    const t = setInterval(() => setI((x) => (x + 1) % hero.length), 8000);
    return () => clearInterval(t);
  }, [hero.length]);

  const { cont } = historyLists(pdata);
  const favs = pdata.favs.map((id) => cat.byKey.get('live:' + id)).filter(Boolean);
  const recents = recentChannels(pdata, cat, 20);
  const pins = pdata.pins
    .map((p) => {
      const list = cat[p.kind] || [];
      const items = list.filter((x) => x.cat === p.id);
      return { ...p, items: p.kind === 'live' ? items.slice(0, 20) : [...items].sort(byRecent).slice(0, 20) };
    })
    .filter((p) => p.items.length);
  const h = hero[Math.min(i, hero.length - 1)];
  const eyebrow = h && (ctx.inList(h) ? 'Da sua Minha Lista' : h.type === 'series' ? 'Série em destaque' : 'Adicionado recentemente');

  const favMenu = (c) =>
    dialog.confirm(`Remover ${c.name} dos favoritos?`, { ok: 'Remover', danger: true }).then((ok) => ok && ctx.toggleFav(c));
  const recentMenu = (c) =>
    ctx.ask(c.name, [
      { label: 'Remover do Histórico', onClick: () => ctx.forget('live:' + c.id) },
      { label: pdata.favs.includes(c.id) ? 'Remover dos Favoritos' : 'Favoritar', onClick: () => ctx.toggleFav(c) },
    ]);

  return (
    <div className="page home">
      {h && (
        <section className="hero">
          <Art src={h.backdrop || h.img} name={h.name} className="hero-bg" showName={false} />
          <div className="hero-shade" />
          <div className="hero-info">
            <div className="eyebrow">{eyebrow}</div>
            <h1 className="hero-title">{h.name}</h1>
            <div className="row-gap">
              <button className="pill primary big play-btn" onClick={() => ctx.open(h)}>
                <Icon name="play" size={18} /> Assistir
              </button>
              <RoundButton icon={ctx.inList(h) ? 'check' : 'plus'} on={ctx.inList(h)} label="Minha Lista" onClick={() => ctx.toggleList(h)} />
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
              item={ctx.wideOf(x)}
              shape="wide"
              progress={x.dur ? x.pos / x.dur : 0}
              badge={fmtLeft(x)}
              sub={x.epLabel}
              onClick={() => resume(ctx, x)}
              onLongPress={async () => (await dialog.confirm(`Remover ${x.name} do Continuar Assistindo?`, { ok: 'Remover', danger: true })) && ctx.forget(x.key)}
            />
          ))}
        </Shelf>
      )}

      <Shelf title="Minhas Séries">
        {mySeries.length ? (
          mySeries.map((s) => <Card key={s.id} item={s} onClick={ctx.open} onLongPress={removeList} />)
        ) : (
          <EmptyCard title="Adicionar séries" hint="Use + Minha Lista na página do título" onClick={() => ctx.setTab('Séries')} />
        )}
      </Shelf>

      <Shelf title="Meus Filmes">
        {myMovies.length ? (
          myMovies.map((m) => <Card key={m.id} item={m} onClick={ctx.open} onLongPress={removeList} />)
        ) : (
          <EmptyCard title="Adicionar filmes" hint="Use + Minha Lista na página do título" onClick={() => ctx.setTab('Filmes')} />
        )}
      </Shelf>

      <Shelf title="Filmes Adicionados Recentemente">
        {recentMovies.map((m) => (
          <Card key={m.id} item={m} onClick={ctx.open} onLongPress={ctx.listMenu} />
        ))}
        <SeeAll title="Ver todos os filmes" onClick={() => ctx.openCatalog('movie', null)} />
      </Shelf>

      <Shelf title="Séries Adicionadas Recentemente">
        {recentSeries.map((s) => (
          <Card key={s.id} item={s} onClick={ctx.open} onLongPress={ctx.listMenu} />
        ))}
        <SeeAll title="Ver todas as séries" onClick={() => ctx.openCatalog('series', null)} />
      </Shelf>

      {pins.map((p) => (
        <Shelf key={p.kind + p.id} title={<><Icon name="starFill" size={18} className="star-ico" /> {p.name}</>}>
          {p.items.map((it) =>
            p.kind === 'live' ? (
              <ChannelCard key={it.id} ch={it} onClick={(c) => playLive(ctx, c)} onLongPress={recentMenu} />
            ) : (
              <Card key={it.id} item={it} onClick={ctx.open} onLongPress={ctx.listMenu} />
            ),
          )}
          {p.kind !== 'live' && (
            <SeeAll
              title={`${p.kind === 'series' ? 'Ver todas em' : 'Ver todos em'} ${p.name}`}
              onClick={() => ctx.openCatalog(p.kind, p.id)}
            />
          )}
        </Shelf>
      ))}

      <Shelf title={pins.length ? 'Mais categorias' : 'Suas categorias'}>
        <EmptyCard title="Adicionar categoria" hint="Fixe uma categoria no Início" onClick={() => setPicker(true)} />
      </Shelf>

      {favs.length > 0 && (
        <Shelf title="Canais Favoritos">
          {favs.map((c) => (
            <ChannelCard key={c.id} ch={c} onClick={(x) => playLive(ctx, x)} onLongPress={favMenu} />
          ))}
        </Shelf>
      )}

      {recents.length > 0 && (
        <Shelf title="Canais Assistidos Recentemente">
          {recents.map((c) => (
            <ChannelCard key={c.id} ch={c} onClick={(x) => playLive(ctx, x)} onLongPress={recentMenu} />
          ))}
        </Shelf>
      )}

      {picker && <CategoryPicker ctx={ctx} onClose={() => setPicker(false)} />}
    </div>
  );
}
