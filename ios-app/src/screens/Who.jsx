import React, { useState } from 'react';
import { COLORS } from '../lib/store.js';

/** "Quem está assistindo?": cada pessoa tem a própria Minha Lista, histórico e joinhas. */
export default function Who({ people, setPeople, onPick }) {
  const [edit, setEdit] = useState(false);
  const add = () => {
    const name = prompt('Nome da pessoa');
    if (!name) return;
    const id = name.toLowerCase().replace(/[^a-z0-9]+/g, '') + '-' + Date.now().toString(36);
    setPeople([...people, { id, name: name.trim(), color: COLORS[people.length % COLORS.length] }]);
  };
  const rename = (p) => {
    const name = prompt('Novo nome', p.name);
    if (name) setPeople(people.map((x) => (x.id === p.id ? { ...x, name: name.trim() } : x)));
  };
  const remove = (p) => {
    if (people.length > 1 && confirm(`Remover ${p.name}? A lista e o histórico dessa pessoa somem.`)) {
      localStorage.removeItem('holos.p.' + p.id);
      setPeople(people.filter((x) => x.id !== p.id));
    }
  };
  return (
    <div className="who">
      <div className="ambient" />
      <h1>Quem está assistindo?</h1>
      <div className="who-row">
        {people.map((p) => (
          <div key={p.id} className="who-item">
            <button className="avatar" style={{ background: p.color }} onClick={() => (edit ? rename(p) : onPick(p.id))}>
              {p.name.slice(0, 1)}
            </button>
            <div className="who-name" onClick={() => (edit ? rename(p) : onPick(p.id))}>
              {p.name}
            </div>
            {edit && people.length > 1 && (
              <button className="link danger" onClick={() => remove(p)}>
                Remover
              </button>
            )}
          </div>
        ))}
        {edit && (
          <div className="who-item">
            <button className="avatar add" onClick={add}>
              +
            </button>
            <div className="who-name">Adicionar</div>
          </div>
        )}
      </div>
      <button className="pill" onClick={() => setEdit(!edit)}>
        {edit ? 'Pronto' : 'Editar pessoas'}
      </button>
    </div>
  );
}
