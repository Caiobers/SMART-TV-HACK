import React, { useEffect, useRef, useState } from 'react';

export const TABS = ['Busca', 'Início', 'Minha Lista', 'Filmes', 'Séries', 'TV ao Vivo', 'Ajustes'];

/** Gradiente determinístico por nome (o mesmo efeito "aurora" dos cards sem arte do Android). */
export function hueOf(s) {
  let h = 0;
  for (let i = 0; i < (s || '').length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0;
  return h % 360;
}
export const aurora = (name) => {
  const h = hueOf(name);
  return `radial-gradient(120% 90% at 30% 15%, hsl(${h} 85% 58%) 0%, hsl(${(h + 40) % 360} 70% 32%) 45%, #0d0d12 100%)`;
};

/** Imagem com fallback: se a arte falhar, mostra o gradiente com o nome. */
export function Art({ src, name, className = '', showName = true }) {
  const [bad, setBad] = useState(!src);
  useEffect(() => setBad(!src), [src]);
  return (
    <div className={'art ' + className} style={bad ? { background: aurora(name) } : undefined}>
      {!bad && <img src={src} alt="" loading="lazy" decoding="async" onError={() => setBad(true)} />}
      {bad && showName && <span className="art-name">{name}</span>}
    </div>
  );
}

export function Card({ item, shape = 'poster', onClick, progress, badge, sub, onLongPress }) {
  const t = useRef(0);
  const long = useRef(false);
  const start = () => {
    if (!onLongPress) return;
    long.current = false;
    t.current = setTimeout(() => {
      long.current = true;
      onLongPress(item);
    }, 550);
  };
  const end = () => clearTimeout(t.current);
  return (
    <button
      className={`card card-${shape}`}
      onClick={() => !long.current && onClick && onClick(item)}
      onTouchStart={start}
      onTouchEnd={end}
      onTouchMove={end}
      onContextMenu={(e) => {
        if (onLongPress) {
          e.preventDefault();
          onLongPress(item);
        }
      }}
    >
      <Art src={item.img} name={item.name} className={shape === 'square' ? 'contain' : ''} showName={shape !== 'wide'} />
      {badge && <span className="badge">{badge}</span>}
      {shape === 'wide' && (
        <div className="wide-foot">
          <div className="wide-title">{item.name}</div>
          {sub && <div className="wide-sub">{sub}</div>}
          {progress != null && (
            <div className="track">
              <div className="bar" style={{ width: `${Math.min(100, Math.max(2, progress * 100))}%` }} />
            </div>
          )}
        </div>
      )}
      {shape === 'square' && <div className="sq-name">{item.name}</div>}
    </button>
  );
}

export function Shelf({ title, children, action }) {
  return (
    <section className="shelf">
      <div className="shelf-head">
        <h2>{title}</h2>
        {action}
      </div>
      <div className="shelf-row">{children}</div>
    </section>
  );
}

export function EmptyCard({ title, hint, onClick }) {
  return (
    <button className="card card-poster empty" onClick={onClick}>
      <div className="plus">+</div>
      <div className="empty-t">{title}</div>
      <div className="empty-h">{hint}</div>
    </button>
  );
}

function Clock() {
  const [now, setNow] = useState(new Date());
  useEffect(() => {
    const t = setInterval(() => setNow(new Date()), 15000);
    return () => clearInterval(t);
  }, []);
  return <div className="clock glass">{now.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' })}</div>;
}

export function NavBar({ tab, onTab, person, onPerson }) {
  const ref = useRef(null);
  useEffect(() => {
    const el = ref.current && ref.current.querySelector('.tab.on');
    if (el) el.scrollIntoView({ inline: 'center', block: 'nearest', behavior: 'smooth' });
  }, [tab]);
  return (
    <header className="nav">
      <nav className="tabs glass" ref={ref}>
        {TABS.map((t) => (
          <button key={t} className={'tab' + (t === tab ? ' on' : '')} onClick={() => onTab(t)}>
            {t === 'Busca' && <SearchIcon />}
            {t}
          </button>
        ))}
      </nav>
      <div className="nav-right">
        <Clock />
        {person && (
          <button className="avatar sm" style={{ background: person.color }} onClick={onPerson} title="Trocar pessoa">
            {person.name.slice(0, 1)}
          </button>
        )}
      </div>
    </header>
  );
}

export const SearchIcon = () => (
  <svg className="ico" viewBox="0 0 24 24" width="16" height="16" aria-hidden="true">
    <circle cx="10.5" cy="10.5" r="6.5" fill="none" stroke="currentColor" strokeWidth="2.4" />
    <path d="M15.5 15.5L21 21" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" />
  </svg>
);

export function Pill({ children, on, onClick, primary }) {
  return (
    <button className={'pill' + (on ? ' on' : '') + (primary ? ' primary' : '')} onClick={onClick}>
      {children}
    </button>
  );
}

export function Spinner({ label }) {
  return (
    <div className="spin-wrap">
      <div className="spinner" />
      {label && <div className="spin-label">{label}</div>}
    </div>
  );
}

export function Sheet({ title, onClose, children }) {
  return (
    <div className="sheet-bg" onClick={onClose}>
      <div className="sheet glass-strong" onClick={(e) => e.stopPropagation()}>
        <div className="sheet-head">
          <h2>{title}</h2>
          <button className="x" onClick={onClose} aria-label="Fechar">
            ✕
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

/** Grade com renderização incremental (catálogos de 20 mil títulos não podem ir de uma vez). */
export function Grid({ items, render, page = 60, className = 'grid' }) {
  const [n, setN] = useState(page);
  const sentinel = useRef(null);
  useEffect(() => setN(page), [items, page]);
  useEffect(() => {
    const el = sentinel.current;
    if (!el) return;
    const io = new IntersectionObserver((es) => es[0].isIntersecting && setN((x) => x + page), { rootMargin: '800px' });
    io.observe(el);
    return () => io.disconnect();
  }, [items, page]);
  return (
    <>
      <div className={className}>{items.slice(0, n).map(render)}</div>
      {n < items.length && <div ref={sentinel} className="sentinel" />}
    </>
  );
}
