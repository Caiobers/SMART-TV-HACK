/**
 * Capas dos títulos da Minha Lista: primeiro as do provedor (get_vod_info / get_series_info);
 * se o provedor não tiver pôster, procura no catálogo da Apple (iTunes Search, sem chave) pelo nome
 * e ano, em 600×900. Usado pela atualização automática e pelo botão em Ajustes.
 */
const norm = (s) =>
  (s || '')
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, ' ')
    .trim();

/** Tira marcas do provedor: "[L]", "4K", "(2019)", "Dublado", "| 1080p"... */
export function cleanName(name) {
  return (name || '')
    .replace(/\[[^\]]*\]/g, ' ')
    .replace(/\((19|20)\d{2}\)/g, ' ')
    .replace(/\b(4k|uhd|fhd|hd|1080p|720p|dublado|dub|legendado|leg|nacional|dual|audio|hdr|cam|ts)\b/gi, ' ')
    .replace(/[|•·-]+\s*$/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

const yearOf = (name) => {
  const m = (name || '').match(/\b(19|20)\d{2}\b/);
  return m ? m[0] : '';
};

export async function applePoster(name, type, year = '') {
  const q = cleanName(name);
  if (!q) return '';
  const entity = type === 'movie' ? 'movie' : 'tvSeason';
  const url = `https://itunes.apple.com/search?term=${encodeURIComponent(q)}&media=${type === 'movie' ? 'movie' : 'tvShow'}&entity=${entity}&limit=10&country=br`;
  try {
    const r = await fetch(url);
    const j = await r.json();
    const list = (j && j.results) || [];
    const want = norm(q);
    const score = (x) => {
      const t = norm(x.trackName || x.collectionName || x.artistName || '');
      let s = 0;
      if (t === want) s += 3;
      else if (t.startsWith(want) || want.startsWith(t)) s += 2;
      else if (t.includes(want)) s += 1;
      if (year && (x.releaseDate || '').startsWith(year)) s += 2;
      return s;
    };
    const best = list.map((x) => [score(x), x]).sort((a, b) => b[0] - a[0])[0];
    if (!best || best[0] < 1 || !best[1].artworkUrl100) return '';
    return best[1].artworkUrl100.replace(/\/\d+x\d+(bb|cc)?\.(jpg|png|webp)$/i, type === 'movie' ? '/600x900bb.jpg' : '/600x600bb.jpg');
  } catch {
    return '';
  }
}

/** {img, wide} para um item da Minha Lista ("movie:12" / "series:34"). */
export async function findArt(api, key, name) {
  const [type, id] = key.split(':');
  let img = '';
  let wide = '';
  let year = yearOf(name);
  try {
    const o = type === 'movie' ? await api.vodInfo(id) : await api.seriesInfo(id);
    const info = (o && o.info) || {};
    const back = Array.isArray(info.backdrop_path) ? info.backdrop_path[0] : info.backdrop_path;
    img = (type === 'movie' ? info.movie_image || info.cover_big : info.cover || info.cover_big) || '';
    wide = back || '';
    year = year || (info.releasedate || info.release_date || info.releaseDate || '').slice(0, 4);
  } catch {}
  if (!img) img = await applePoster(name, type, year);
  return { img, wide };
}
