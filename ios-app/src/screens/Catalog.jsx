import React, { useMemo, useState } from 'react';
import { Card, Grid } from '../components/ui.jsx';

/** Filmes / Séries: categorias à esquerda (com busca de categoria) e grade de pôsteres. */
export default function Catalog({ ctx, kind }) {
  const { cat } = ctx;
  const all = cat[kind];
  const cats = cat.cats[kind];
  const [sel, setSel] = useState('__recent');
  const [q, setQ] = useState('');

  const counts = useMemo(() => {
    const m = new Map();
    for (const it of all) m.set(it.cat, (m.get(it.cat) || 0) + 1);
    return m;
  }, [all]);

  const items = useMemo(() => {
    if (sel === '__recent') return [...all].sort((a, b) => b.added - a.added).slice(0, 300);
    if (sel === '__all') return [...all].sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'));
    return all.filter((x) => x.cat === sel);
  }, [all, sel]);

  const shown = cats.filter((c) => counts.get(c.id) && (!q || c.name.toLowerCase().includes(q.toLowerCase())));

  return (
    <div className="page split">
      <aside className="cats glass">
        <input className="field" placeholder="Buscar categoria" value={q} onChange={(e) => setQ(e.target.value)} />
        <div className="cat-list">
          {!q && (
            <>
              <button className={'cat' + (sel === '__recent' ? ' on' : '')} onClick={() => setSel('__recent')}>
                Adicionados recentemente
              </button>
              <button className={'cat' + (sel === '__all' ? ' on' : '')} onClick={() => setSel('__all')}>
                Todos (A–Z) <span>{all.length}</span>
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
        <Grid items={items} render={(it) => <Card key={it.id} item={it} onClick={ctx.open} />} />
        {!items.length && <div className="center-msg">Nada nesta categoria.</div>}
      </section>
    </div>
  );
}
