import { liveSources } from './player.js';
import { isFinished } from './store.js';

export function playMovie(ctx, m, startAt = 0) {
  ctx.play({
    sources: [ctx.api.movieUrl(m.id, m.ext)],
    title: m.name,
    startAt,
    meta: { key: 'movie:' + m.id, type: 'movie', id: m.id, name: m.name, img: m.img, ext: m.ext },
  });
}

/** ep: {id, title, season, episode, ext}; series: item da lista. */
export function playEpisode(ctx, series, ep, startAt = 0) {
  const label = `T${ep.season}E${ep.episode}`;
  ctx.play({
    sources: [ctx.api.episodeUrl(ep.id, ep.ext)],
    title: `${series.name} · ${label}${ep.title ? ' · ' + ep.title : ''}`,
    startAt,
    meta: {
      key: 'series:' + series.id,
      type: 'series',
      id: series.id,
      name: series.name,
      img: series.img,
      epId: ep.id,
      epLabel: label,
      epTitle: ep.title || '',
      ext: ep.ext,
      season: ep.season,
      episode: ep.episode,
    },
  });
}

export function playLive(ctx, ch) {
  ctx.markLive(ch);
  return ctx.play({ sources: liveSources(ctx.api, ch.id, ctx.prefs.liveFormat), title: ch.name, live: true });
}

/** Retoma um item do histórico (Continuar Assistindo). */
export function resume(ctx, h) {
  if (h.type === 'movie') return playMovie(ctx, h, h.pos);
  if (h.type === 'series' && h.epId)
    return playEpisode(ctx, h, { id: h.epId, title: h.epTitle, season: h.season, episode: h.episode, ext: h.ext }, h.pos);
}

export function historyLists(pdata) {
  const all = Object.entries(pdata.history)
    .filter(([k]) => !k.startsWith('ep:') && !k.startsWith('live:'))
    .map(([, v]) => v)
    .sort((a, b) => b.at - a.at);
  return { cont: all.filter((h) => !isFinished(h)), done: all.filter((h) => isFinished(h)) };
}

/** Canais vistos por último (mais recente primeiro). */
export function recentChannels(pdata, cat, limit = 30) {
  return Object.entries(pdata.history)
    .filter(([k]) => k.startsWith('live:'))
    .map(([k, v]) => ({ h: v, ch: cat.byKey.get(k) }))
    .filter((x) => x.ch)
    .sort((a, b) => b.h.at - a.h.at)
    .slice(0, limit)
    .map((x) => x.ch);
}

/** Ordem de "adicionados recentemente" do Android: com capa primeiro, depois os mais novos. */
export const byRecent = (a, b) => (!a.img - !b.img) || b.added - a.added;
