// Ponte para o TMDB: as TVs pedem aqui e esta função busca no TMDB com a chave do projeto.
// A chave fica só no painel do Vercel (variável de ambiente TMDB_KEY), nunca no código.
// Uso: /api/tmdb?path=trending/all/week  |  ?path=movie/now_playing?region=BR  |  ?path=tv/123/watch/providers
//      ?path=movie/123  |  ?path=tv/123  -> ficha enxuta (duração, elenco, logo, trailer, parecidos e onde assistir)
// Só aceita esses caminhos, e o Vercel guarda a resposta por horas: poucas chamadas chegam ao TMDB.

const ALLOWED = [
  { re: /^trending\/(all|movie|tv)\/(day|week)$/, ttl: 6 * 3600 },
  { re: /^movie\/now_playing$/, ttl: 6 * 3600 },
  { re: /^(movie|tv)\/\d{1,9}\/watch\/providers$/, ttl: 24 * 3600 },
  { re: /^(movie|tv)\/\d{1,9}$/, ttl: 24 * 3600, slim: true },
];

module.exports = async (req, res) => {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Content-Type', 'application/json; charset=utf-8');

  const key = (process.env.TMDB_KEY || '').trim();
  if (!key) return fail(res, 503, 'TMDB_KEY não configurada no Vercel');

  const raw = String((req.query && req.query.path) || '');
  const [path, qs = ''] = raw.split('?');
  const rule = ALLOWED.find((r) => r.re.test(path));
  if (!rule) return fail(res, 400, 'caminho não permitido');

  // Só repassa parâmetros conhecidos e com formato esperado.
  const params = new URLSearchParams({ language: 'pt-BR' });
  const extra = new URLSearchParams(qs);
  const region = extra.get('region') || (req.query && req.query.region);
  if (region && /^[A-Z]{2}$/.test(region)) params.set('region', region);
  const page = extra.get('page') || (req.query && req.query.page);
  if (page && /^\d{1,3}$/.test(page)) params.set('page', page);

  if (rule.slim) {
    const age = path.startsWith('tv/') ? 'content_ratings' : 'release_dates';
    params.set('append_to_response', 'credits,images,videos,recommendations,watch/providers,' + age);
    params.set('include_image_language', 'pt,en,null');
    params.set('include_video_language', 'pt,en');
  }

  const bearer = key.startsWith('eyJ');
  if (!bearer) params.set('api_key', key);
  const headers = { Accept: 'application/json' };
  if (bearer) headers.Authorization = 'Bearer ' + key;

  try {
    const r = await fetch('https://api.themoviedb.org/3/' + path + '?' + params, { headers });
    const body = await r.text();
    if (!r.ok) return fail(res, r.status === 401 ? 502 : r.status, 'TMDB respondeu ' + r.status);
    res.setHeader('Cache-Control', `public, s-maxage=${rule.ttl}, stale-while-revalidate=86400`);
    res.status(200).send(rule.slim ? JSON.stringify(slim(JSON.parse(body), path.startsWith('tv/'))) : body);
  } catch (e) {
    fail(res, 502, 'não deu para falar com o TMDB');
  }
};

function fail(res, status, msg) {
  res.setHeader('Cache-Control', 'no-store');
  res.status(status).send(JSON.stringify({ error: msg }));
}

// A ficha completa do TMDB passa de 200 KB; as TVs só usam isto aqui.
function slim(d, tv) {
  const list = (o, k) => (o && Array.isArray(o[k]) ? o[k] : []);
  const crew = list(d.credits, 'crew');
  const br = ((d['watch/providers'] || {}).results || {}).BR || {};
  return {
    id: d.id,
    runtime: tv ? (list(d, 'episode_run_time')[0] || 0) : d.runtime || 0,
    seasons: tv ? d.number_of_seasons || 0 : 0,
    age: ageRating(d, tv),
    tagline: d.tagline || '',
    director: tv ? list(d, 'created_by').slice(0, 2).map((p) => p.name).join(' e ')
      : crew.filter((p) => p.job === 'Director').slice(0, 2).map((p) => p.name).join(' e '),
    cast: list(d.credits, 'cast').slice(0, 6).map((p) => ({ name: p.name, role: p.character || '', photo: p.profile_path || null })),
    logo: pickLogo(list(d.images, 'logos')),
    trailer: pickTrailer(list(d.videos, 'results')),
    similar: list(d.recommendations, 'results').filter((r) => r.poster_path && r.backdrop_path).slice(0, 10).map((r) => ({
      id: r.id, media_type: r.media_type || (tv ? 'tv' : 'movie'), title: r.title || r.name, original_title: r.original_title || r.original_name || '', overview: r.overview || '',
      poster_path: r.poster_path, backdrop_path: r.backdrop_path, vote_average: r.vote_average || 0,
      release_date: r.release_date || r.first_air_date || '', genre_ids: r.genre_ids || [],
    })),
    providers: list(br, 'flatrate').map((p) => ({ provider_name: p.provider_name, logo_path: p.logo_path })),
  };
}

function ageRating(d, tv) {
  if (tv) {
    const r = ((d.content_ratings || {}).results || []).find((x) => x.iso_3166_1 === 'BR');
    return (r && r.rating) || '';
  }
  const r = ((d.release_dates || {}).results || []).find((x) => x.iso_3166_1 === 'BR');
  const c = r && r.release_dates.find((x) => x.certification);
  return (c && c.certification) || '';
}

// Logo em português; se não houver, em inglês; depois sem idioma. SVG fica de fora (o Fire TV não abre).
function pickLogo(logos) {
  const ok = logos.filter((l) => /\.png$/i.test(l.file_path || ''));
  for (const lang of ['pt', 'en', null]) {
    const best = ok.filter((l) => (l.iso_639_1 || null) === lang).sort((a, b) => (b.vote_average || 0) - (a.vote_average || 0))[0];
    if (best) return { path: best.file_path, ratio: best.aspect_ratio || 0 };
  }
  return null;
}

// Trailer do YouTube: em português primeiro, trailer antes de teaser, oficial antes dos outros.
function pickTrailer(videos) {
  const score = (v) => (v.iso_639_1 === 'pt' ? 4 : 0) + (v.type === 'Trailer' ? 2 : 0) + (v.official ? 1 : 0);
  const best = videos.filter((v) => v.site === 'YouTube' && /^(Trailer|Teaser)$/.test(v.type) && /^[\w-]{6,20}$/.test(v.key || ''))
    .sort((a, b) => score(b) - score(a))[0];
  return best ? best.key : null;
}
