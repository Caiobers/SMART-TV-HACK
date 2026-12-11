// Cliente da Xtream Codes API (player_api.php), o mesmo contrato usado pelo Holos TV do Android
// (player/java/com/lumen/play/data/Sync.java). No iOS as chamadas passam pelo CapacitorHttp
// (capacitor.config.json), que faz a requisição pelo lado nativo: sem CORS e sem bloqueio de http.

export function normalizeServer(raw) {
  let s = (raw || '').trim();
  if (!s) return '';
  if (!/^https?:\/\//i.test(s)) s = 'http://' + s;
  s = s.replace(/\/+$/, '');
  s = s.replace(/\/(player_api|get)\.php.*$/i, '');
  return s;
}

const enc = encodeURIComponent;

export function makeApi(acc) {
  const base = normalizeServer(acc.server);
  const u = acc.user;
  const p = acc.pass;
  const apiUrl = (action, extra = '') =>
    `${base}/player_api.php?username=${enc(u)}&password=${enc(p)}${action ? `&action=${action}` : ''}${extra}`;

  async function get(action, extra, timeoutMs = 45000) {
    const ctrl = new AbortController();
    const t = setTimeout(() => ctrl.abort(), timeoutMs);
    try {
      const r = await fetch(apiUrl(action, extra), { signal: ctrl.signal, headers: { Accept: 'application/json' } });
      if (!r.ok) throw new Error(`Servidor respondeu ${r.status}`);
      const txt = await r.text();
      if (!txt) return null;
      try {
        return JSON.parse(txt);
      } catch {
        throw new Error('Resposta inválida do servidor (não é JSON).');
      }
    } catch (e) {
      if (e.name === 'AbortError') throw new Error('O servidor demorou demais para responder.');
      throw e;
    } finally {
      clearTimeout(t);
    }
  }

  const arr = (x) => (Array.isArray(x) ? x : x && typeof x === 'object' ? Object.values(x) : []);

  return {
    base,
    async login() {
      const o = await get('', '', 20000);
      if (!o || !o.user_info) throw new Error('Servidor não parece ser Xtream Codes.');
      if (String(o.user_info.auth) === '0') throw new Error('Usuário ou senha incorretos.');
      return o;
    },
    async categories(kind) {
      return arr(await get(`get_${kind}_categories`));
    },
    async streams(kind) {
      return arr(await get(kind === 'series' ? 'get_series' : `get_${kind}_streams`, '', 120000));
    },
    vodInfo: (id) => get('get_vod_info', `&vod_id=${enc(id)}`),
    seriesInfo: (id) => get('get_series_info', `&series_id=${enc(id)}`),
    async shortEpg(id, limit = 2) {
      const o = await get('get_short_epg', `&stream_id=${enc(id)}&limit=${limit}`, 15000);
      return arr(o && o.epg_listings).map((x) => ({
        title: b64(x.title),
        desc: b64(x.description),
        start: Number(x.start_timestamp) || Date.parse(x.start) / 1000 || 0,
        end: Number(x.stop_timestamp) || Date.parse(x.end) / 1000 || 0,
      }));
    },
    liveUrl: (id, fmt = 'm3u8') => `${base}/live/${enc(u)}/${enc(p)}/${id}.${fmt}`,
    movieUrl: (id, ext = 'mp4') => `${base}/movie/${enc(u)}/${enc(p)}/${id}.${ext || 'mp4'}`,
    episodeUrl: (id, ext = 'mp4') => `${base}/series/${enc(u)}/${enc(p)}/${id}.${ext || 'mp4'}`,
  };
}

/** EPG da Xtream vem em base64 (UTF-8). */
function b64(s) {
  if (!s) return '';
  try {
    const bin = atob(s);
    const bytes = Uint8Array.from(bin, (c) => c.charCodeAt(0));
    return new TextDecoder('utf-8').decode(bytes);
  } catch {
    return s;
  }
}

/** Normaliza as listas cruas da API num formato só, igual para as três abas. */
export function shapeLive(x) {
  return {
    type: 'live',
    id: String(x.stream_id),
    name: x.name || 'Canal',
    img: x.stream_icon || '',
    cat: String(x.category_id ?? ''),
    num: Number(x.num) || 0,
    epgId: x.epg_channel_id || '',
    archive: Number(x.tv_archive) || 0,
  };
}

export function shapeVod(x) {
  return {
    type: 'movie',
    id: String(x.stream_id),
    name: x.name || 'Filme',
    img: x.stream_icon || '',
    cat: String(x.category_id ?? ''),
    added: Number(x.added) || 0,
    rating: Number(x.rating) || 0,
    ext: x.container_extension || 'mp4',
  };
}

export function shapeSeries(x) {
  return {
    type: 'series',
    id: String(x.series_id),
    name: x.name || 'Série',
    img: x.cover || '',
    cat: String(x.category_id ?? ''),
    added: Number(x.last_modified) || 0,
    rating: Number(x.rating) || 0,
    plot: x.plot || '',
    backdrop: Array.isArray(x.backdrop_path) ? x.backdrop_path[0] || '' : x.backdrop_path || '',
  };
}

export function shapeCat(x) {
  return { id: String(x.category_id), name: x.category_name || 'Sem nome' };
}

// Mesma regra do Android (Prefs.adultName).
const ADULT = /(adult|xxx|\+18|18\+|porn|erot|sexy|playboy|hentai)/i;
export const isAdultCat = (name) => ADULT.test((name || '').normalize('NFD').replace(/[\u0300-\u036f]/g, ''));
const RELEASE = /(lan.amento|estreia|estr.ia|new release)/i;
export const isReleaseCat = (name) => RELEASE.test(name || '');
