import React from 'react';
import { Card, Shelf, dialog } from '../components/ui.jsx';
import { historyLists, resume } from '../lib/actions.js';
import { fmtLeft } from '../lib/store.js';

/** Minha Lista do Android: Continuar Assistindo, Séries, Filmes e Já assistidos (vistos até o fim ou avaliados). */
export default function MyList({ ctx }) {
  const { cat, pdata } = ctx;
  const { cont, done } = historyLists(pdata);
  const mine = pdata.myList.map((k) => cat.byKey.get(k)).filter(Boolean).map(ctx.withArt);
  const ser = mine.filter((x) => x.type === 'series');
  const vod = mine.filter((x) => x.type === 'movie');
  const seen = new Set();
  const watched = [];
  for (const h of done) {
    const it = cat.byKey.get(h.key);
    if (it && !seen.has(h.key)) seen.add(h.key) && watched.push(it);
  }
  for (const k of Object.keys(pdata.ratings)) {
    const it = cat.byKey.get(k);
    if (it && !seen.has(k)) seen.add(k) && watched.push(it);
  }
  const rateBadge = (it) => ({ 1: '👍', '-1': '👎' })[pdata.ratings[`${it.type}:${it.id}`]] || null;
  const removeList = async (it) => (await dialog.confirm(`Remover ${it.name} da Minha Lista?`, { ok: 'Remover', danger: true })) && ctx.toggleList(it);

  if (!cont.length && !mine.length && !watched.length)
    return (
      <div className="page">
        <div className="center-msg">
          <h2>Sua lista está vazia</h2>
          <p>Abra um filme ou série e toque em + Minha Lista.</p>
          <button className="pill primary" onClick={() => ctx.setTab('Filmes')}>
            Ver filmes
          </button>
        </div>
      </div>
    );

  return (
    <div className="page">
      <div className="page-head">
        <h1>Minha Lista</h1>
      </div>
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
      {ser.length > 0 && (
        <Shelf title="Séries">
          {ser.map((it) => (
            <Card key={it.id} item={it} onClick={ctx.open} onLongPress={removeList} />
          ))}
        </Shelf>
      )}
      {vod.length > 0 && (
        <Shelf title="Filmes">
          {vod.map((it) => (
            <Card key={it.id} item={it} onClick={ctx.open} onLongPress={removeList} />
          ))}
        </Shelf>
      )}
      {watched.length > 0 && (
        <Shelf title="Já assistidos">
          {watched.map((it) => (
            <Card key={it.type + it.id} item={it} badge={rateBadge(it)} onClick={ctx.open} onLongPress={ctx.listMenu} />
          ))}
        </Shelf>
      )}
      <p className="muted small">Segure um título para tirá-lo da lista.</p>
    </div>
  );
}
