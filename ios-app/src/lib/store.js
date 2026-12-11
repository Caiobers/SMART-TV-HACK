// Estado local: conta Xtream, pessoas (Caio/Luana) e, por pessoa, Minha Lista, histórico
// (Continuar Assistindo / Já assistidos), joinhas e canais favoritos. Espelha Users/Db do Android.
const K = 'holos.';

const read = (k, def) => {
  try {
    const v = localStorage.getItem(K + k);
    return v ? JSON.parse(v) : def;
  } catch {
    return def;
  }
};
const write = (k, v) => localStorage.setItem(K + k, JSON.stringify(v));

export const getAccount = () => read('account', null);
export const setAccount = (a) => (a ? write('account', a) : localStorage.removeItem(K + 'account'));
export const accountKey = (a) => (a ? `${a.server}|${a.user}` : '');

export const COLORS = ['#F5C542', '#FF6B8B', '#5AC8FA', '#34C759', '#AF52DE', '#FF9F0A'];
export const getPeople = () =>
  read('people', [
    { id: 'caio', name: 'Caio', color: COLORS[0] },
    { id: 'luana', name: 'Luana', color: COLORS[1] },
  ]);
export const setPeople = (p) => write('people', p);

export const getPrefs = () =>
  read('prefs', { engine: 'native', liveFormat: 'm3u8', hideAdult: true, lastPerson: '' });
export const setPrefs = (p) => write('prefs', p);

const blank = () => ({ myList: [], history: {}, ratings: {}, favs: [] });
export const getPersonData = (id) => ({ ...blank(), ...read('p.' + id, {}) });
export const setPersonData = (id, d) => write('p.' + id, d);

export const itemKey = (it) => `${it.type}:${it.id}`;

/** Considera assistido quando passa de 92% (ou faltam menos de 3 min). */
export function isFinished(h) {
  if (!h || !h.dur) return false;
  return h.pos / h.dur > 0.92 || h.dur - h.pos < 180;
}

export function fmtLeft(h) {
  if (!h || !h.dur) return '';
  const m = Math.max(1, Math.round((h.dur - h.pos) / 60));
  return m >= 60 ? `faltam ${Math.floor(m / 60)}h${String(m % 60).padStart(2, '0')}min` : `faltam ${m} min`;
}
