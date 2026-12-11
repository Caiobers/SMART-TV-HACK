import React from 'react';

/** "Quem está assistindo?": cada pessoa tem a própria Minha Lista, histórico e joinhas.
 *  Renomear, cor e excluir ficam em Ajustes > Pessoas (como no Android). */
export default function Who({ people, onPick }) {
  return (
    <div className="who">
      <div className="ambient" />
      <h1>Quem está assistindo?</h1>
      <div className="who-row">
        {people.map((p) => (
          <button key={p.id} className="who-item" onClick={() => onPick(p.id)}>
            <span className="avatar" style={{ background: p.color }}>
              {p.name.slice(0, 1)}
            </span>
            <span className="who-name">{p.name}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
