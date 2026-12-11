import React, { useState } from 'react';
import { Card, Grid, Pill } from '../components/ui.jsx';

export default function MyList({ ctx }) {
  const { cat, pdata } = ctx;
  const [f, setF] = useState('all');
  const items = pdata.myList.map((k) => cat.byKey.get(k)).filter(Boolean).filter((x) => f === 'all' || x.type === f);
  return (
    <div className="page">
      <div className="page-head">
        <h1>Minha Lista</h1>
        <div className="row-gap">
          <Pill on={f === 'all'} onClick={() => setF('all')}>Tudo</Pill>
          <Pill on={f === 'movie'} onClick={() => setF('movie')}>Filmes</Pill>
          <Pill on={f === 'series'} onClick={() => setF('series')}>Séries</Pill>
        </div>
      </div>
      {items.length ? (
        <Grid items={items} render={(it) => <Card key={it.type + it.id} item={it} onClick={ctx.open} />} />
      ) : (
        <div className="center-msg">
          <h2>Sua lista está vazia</h2>
          <p>Abra um filme ou série e toque em + Minha Lista.</p>
        </div>
      )}
    </div>
  );
}
