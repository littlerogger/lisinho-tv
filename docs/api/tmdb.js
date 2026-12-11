// Ponte para o TMDB: as TVs pedem aqui e esta função busca no TMDB com a chave do projeto.
// A chave fica só no painel do Vercel (variável de ambiente TMDB_KEY), nunca no código.
// Uso: /api/tmdb?path=trending/all/week  |  ?path=movie/now_playing?region=BR  |  ?path=tv/123/watch/providers
// Só aceita esses caminhos, e o Vercel guarda a resposta por horas: poucas chamadas chegam ao TMDB.

const ALLOWED = [
  { re: /^trending\/(all|movie|tv)\/(day|week)$/, ttl: 6 * 3600 },
  { re: /^movie\/now_playing$/, ttl: 6 * 3600 },
  { re: /^(movie|tv)\/\d{1,9}\/watch\/providers$/, ttl: 24 * 3600 },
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

  const bearer = key.startsWith('eyJ');
  if (!bearer) params.set('api_key', key);
  const headers = { Accept: 'application/json' };
  if (bearer) headers.Authorization = 'Bearer ' + key;

  try {
    const r = await fetch('https://api.themoviedb.org/3/' + path + '?' + params, { headers });
    const body = await r.text();
    if (!r.ok) return fail(res, r.status === 401 ? 502 : r.status, 'TMDB respondeu ' + r.status);
    res.setHeader('Cache-Control', `public, s-maxage=${rule.ttl}, stale-while-revalidate=86400`);
    res.status(200).send(body);
  } catch (e) {
    fail(res, 502, 'não deu para falar com o TMDB');
  }
};

function fail(res, status, msg) {
  res.setHeader('Cache-Control', 'no-store');
  res.status(status).send(JSON.stringify({ error: msg }));
}
