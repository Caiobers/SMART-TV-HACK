import React, { useState } from 'react';
import { Pill, Sheet, matchWords } from '../components/ui.jsx';

const KINDS = [
  ['movie', 'Filmes'],
  ['series', 'Séries'],
  ['live', 'TV ao Vivo'],
];

/** "Categorias no Início": toque marca ★ e a categoria vira uma fileira no Início. */
export default function CategoryPicker({ ctx, onClose }) {
  const [kind, setKind] = useState('movie');
  const [q, setQ] = useState('');
  const cats = ctx.cat.cats[kind].filter((c) => matchWords(c.name, q));
  return (
    <Sheet title="Categorias no Início" onClose={onClose}>
      <p className="muted small">Toque para marcar ★ e a categoria vira uma fileira no Início.</p>
      <div className="row-gap wrap">
        {KINDS.map(([k, label]) => (
          <Pill key={k} on={kind === k} onClick={() => setKind(k)}>
            {label}
          </Pill>
        ))}
      </div>
      <input className="field" placeholder="Buscar categoria" value={q} onChange={(e) => setQ(e.target.value)} />
      <div className="picker-list">
        {cats.map((c) => {
          const on = ctx.isPinned({ kind, id: c.id });
          return (
            <button key={c.id} className={'cat' + (on ? ' pinned' : '')} onClick={() => ctx.togglePin({ kind, id: c.id, name: c.name })}>
              {on ? '★' : '☆'} {c.name}
            </button>
          );
        })}
      </div>
    </Sheet>
  );
}
