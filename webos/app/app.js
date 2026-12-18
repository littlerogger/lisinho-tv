/* Lisinho para LG webOS — clima, filmes (TMDB), futebol e NBA (ESPN), notícias (g1) e seus apps.
 * Feito para o navegador da webOS 6 (Chrome 79): nada de ?. / ?? nem CSS gap/inset. */
'use strict';

var SERVICE = 'luna://com.lisinho.lg.service';
var IMG = 'https://image.tmdb.org/t/p/';
var RTV = 'com.meuiptv.app';
var $ = function (id) { return document.getElementById(id); };

/* ================================================================ utilidades */

function el(tag, cls, text) {
  var e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text != null) e.textContent = text;
  return e;
}
function pad(n) { return (n < 10 ? '0' : '') + n; }
var DOW = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'];
var DOW_LONG = ['domingo', 'segunda-feira', 'terça-feira', 'quarta-feira', 'quinta-feira', 'sexta-feira', 'sábado'];
var MON = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro'];

function store(k, v) { try { localStorage.setItem(k, JSON.stringify({ t: Date.now(), v: v })); } catch (e) { } }
function cached(k) { try { var o = JSON.parse(localStorage.getItem(k)); return o || null; } catch (e) { return null; } }
function pref(k, d) { var v = localStorage.getItem('p_' + k); return v == null ? d : v; }
function setPref(k, v) { localStorage.setItem('p_' + k, v); }
function on(k) { return pref(k, '1') === '1'; }

function luna(uri, params, cb) {
  try {
    var b = new PalmServiceBridge();
    b.onservicecallback = function (m) { try { cb && cb(JSON.parse(m)); } catch (e) { } };
    b.call(uri, JSON.stringify(params || {}));
    return b;
  } catch (e) { cb && cb({ returnValue: false, errorText: String(e) }); return null; }
}

function getJSON(url, bearer) {
  var h = { Accept: 'application/json' };
  if (bearer) h.Authorization = 'Bearer ' + bearer;
  return fetch(url, { headers: h }).then(function (r) {
    if (!r.ok) throw new Error('HTTP ' + r.status);
    return r.json();
  });
}

/** Texto bruto; se o site não liberar acesso direto (CORS), busca pelo serviço do app. */
function getText(url) {
  return fetch(url).then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.text(); })
    .catch(function () {
      return new Promise(function (ok, fail) {
        luna(SERVICE + '/fetch', { url: url }, function (r) { r && r.returnValue ? ok(r.text) : fail(new Error(r && r.errorText)); });
      });
    });
}

var toastTimer;
function toast(msg, ms) {
  var t = $('toast');
  t.textContent = msg;
  t.classList.remove('hidden');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(function () { t.classList.add('hidden'); }, ms || 4000);
}

/* ================================================================ relógio */

function tick() {
  var d = new Date();
  $('clock').textContent = pad(d.getHours()) + ':' + pad(d.getMinutes());
  $('date').textContent = DOW_LONG[d.getDay()].charAt(0).toUpperCase() + DOW_LONG[d.getDay()].slice(1) + ', ' + d.getDate() + ' de ' + MON[d.getMonth()];
}

/* ================================================================ clima (Open-Meteo) */

/* WEATHER_SVG: gerado por tools/icones_clima.py (mesmos desenhos do Fire TV) */
var WEATHER_SVG = {
  sun: '<circle cx="12" cy="12" r="4.2" fill="#FFD54F"/><path d="M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M18.7 5.3l-1.6 1.6M6.9 17.1l-1.6 1.6" fill="none" stroke="#FFD54F" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
  moon: '<path d="M15.5 3.5a8.5 8.5 0 1 0 5 13.6A7 7 0 0 1 15.5 3.5z" fill="#FFE082"/>',
  cloud: '<path d="M7.5 18.5h9.5a4 4 0 0 0 .4-8 5.5 5.5 0 0 0-10.5 1.4 3.3 3.3 0 0 0 .6 6.6z" fill="#CFD8DC"/>',
  sunCloud: '<circle cx="8.5" cy="8.5" r="3.6" fill="#FFD54F"/><path d="M9 19h8.5a3.6 3.6 0 0 0 .3-7.2 5 5 0 0 0-9.5 1.3A3 3 0 0 0 9 19z" fill="#E0E6EA"/>',
  fog: '<path d="M4 9h16M3 13h18M5 17h14" fill="none" stroke="#B0BEC5" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  drizzle: '<path d="M7.5 14.5h9.5a3.8 3.8 0 0 0 .4-7.6 5.3 5.3 0 0 0-10.1 1.3 3.2 3.2 0 0 0 .2 6.3z" fill="#CFD8DC"/><path d="M9 17.5l-.6 1.6M13 17.5l-.6 1.6M17 17.5l-.6 1.6" fill="none" stroke="#4FC3F7" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
  rain: '<path d="M7.5 13.5h9.5a3.8 3.8 0 0 0 .4-7.6 5.3 5.3 0 0 0-10.1 1.3 3.2 3.2 0 0 0 .2 6.3z" fill="#B0BEC5"/><path d="M8.5 16l-1.2 3.5M12.5 16l-1.2 3.5M16.5 16l-1.2 3.5" fill="none" stroke="#4FC3F7" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"/>',
  snow: '<path d="M7.5 13.5h9.5a3.8 3.8 0 0 0 .4-7.6 5.3 5.3 0 0 0-10.1 1.3 3.2 3.2 0 0 0 .2 6.3z" fill="#CFD8DC"/><circle cx="8.5" cy="17.5" r="1.1" fill="#FFFFFF"/><circle cx="12.5" cy="19" r="1.1" fill="#FFFFFF"/><circle cx="16.5" cy="17.5" r="1.1" fill="#FFFFFF"/>',
  storm: '<path d="M7.5 13h9.5a3.8 3.8 0 0 0 .4-7.6 5.3 5.3 0 0 0-10.1 1.3 3.2 3.2 0 0 0 .2 6.3z" fill="#90A4AE"/><path d="M12.8 13.5l-2.6 4h2.4l-1.4 4 4-5.2h-2.5l1.4-2.8z" fill="#FFD54F"/>',
  temp: '<path d="M10 4a2 2 0 0 1 4 0v9.5a4 4 0 1 1-4 0z" fill="none" stroke="#EF9A9A" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
  drop: '<path d="M12 3.5c2.8 3.6 5 6.4 5 9.4a5 5 0 0 1-10 0c0-3 2.2-5.8 5-9.4z" fill="#4FC3F7"/>'
};
/* /WEATHER_SVG */

function wIconName(c, day) {
  if (c === 0) return day ? 'sun' : 'moon';
  if (c === 1) return day ? 'sunCloud' : 'moon';
  if (c === 2) return 'sunCloud';
  if (c === 3) return 'cloud';
  if (c === 45 || c === 48) return 'fog';
  if (c >= 51 && c <= 57) return 'drizzle';
  if (c >= 61 && c <= 67) return 'rain';
  if (c >= 71 && c <= 77) return 'snow';
  if (c >= 80 && c <= 82) return 'rain';
  if (c >= 95) return 'storm';
  return 'temp';
}
/* desenho em SVG (igual em todas as TVs; não depende da fonte de emoji do aparelho) */
function wsvg(name, size) {
  return '<svg viewBox="0 0 24 24" width="' + size + '" height="' + size + '" style="vertical-align:middle">' + WEATHER_SVG[name] + '</svg>';
}
function wIcon(c, day, size) { var e = el('div', 'ic'); e.innerHTML = wsvg(wIconName(c, day), size); return e; }
function wDesc(c) {
  if (c === 0) return 'Céu limpo';
  if (c === 1) return 'Poucas nuvens';
  if (c === 2) return 'Parcialmente nublado';
  if (c === 3) return 'Nublado';
  if (c === 45 || c === 48) return 'Neblina';
  if (c >= 51 && c <= 57) return 'Garoa';
  if (c >= 61 && c <= 67) return 'Chuva';
  if (c >= 71 && c <= 77) return 'Neve';
  if (c >= 80 && c <= 82) return 'Pancadas de chuva';
  if (c >= 95) return 'Tempestade';
  return '';
}

function getLoc() {
  var city = pref('city', '').trim();
  var c = cached('loc');
  if (c && c.v.key === city && Date.now() - c.t < 86400000) return Promise.resolve(c.v);
  var p;
  if (city) {
    p = getJSON('https://geocoding-api.open-meteo.com/v1/search?count=1&language=pt&name=' + encodeURIComponent(city.replace(/,.*/, '')))
      .then(function (g) { var r = g.results[0]; return { name: r.name, lat: r.latitude, lon: r.longitude }; });
  } else {
    p = getJSON('http://ip-api.com/json/?fields=status,city,lat,lon')
      .then(function (g) { return { name: g.city, lat: g.lat, lon: g.lon }; })
      .catch(function () {
        return getJSON('https://ipapi.co/json/').then(function (g) { return { name: g.city, lat: g.latitude, lon: g.longitude }; });
      });
  }
  return p.then(function (l) { l.key = city; store('loc', l); return l; });
}

function loadWeather() {
  if (!on('weather')) { $('weather').classList.add('hidden'); return; }
  $('weather').classList.remove('hidden');
  return getLoc().then(function (l) {
    return getJSON('https://api.open-meteo.com/v1/forecast?latitude=' + l.lat.toFixed(4) + '&longitude=' + l.lon.toFixed(4)
      + '&current=temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m'
      + '&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum'
      + '&hourly=weather_code&timezone=auto&forecast_days=4')
      .then(function (j) { j._city = l.name; store('weather', j); renderWeather(j); });
  }).catch(function (e) { console.log('clima', e); });
}

/* Ícone do dia: o Open-Meteo marca o dia com o PIOR tempo de qualquer hora (uma garoa às 23h vira "chuva").
 * Aqui só mostra chuva/trovoada se a chuva prevista for de verdade (>= 1 mm e >= 40%); senão, usa o céu
 * mais comum entre 7h e 20h. A chance de chuva continua aparecendo embaixo. */
function dayIconCode(j, i) {
  var d = j.daily, code = d.weather_code[i];
  var sum = d.precipitation_sum ? (d.precipitation_sum[i] || 0) : 99;
  var prob = d.precipitation_probability_max ? (d.precipitation_probability_max[i] || 0) : 0;
  if (code < 51 || (sum >= 1 && prob >= 40) || !j.hourly || !j.hourly.time) return code;
  var h = j.hourly, day = d.time[i], count = {}, best = 3, bestN = 0;
  for (var k = 0; k < h.time.length; k++) {
    var t = h.time[k];
    if (t.indexOf(day) !== 0) continue;
    var hr = +t.substr(11, 2);
    if (hr < 7 || hr > 20) continue;
    var c = h.weather_code[k];
    if (c >= 51) continue;
    count[c] = (count[c] || 0) + 1;
    if (count[c] > bestN || (count[c] === bestN && c > best)) { best = c; bestN = count[c]; }
  }
  return best;
}

function renderWeather(j) {
  var box = $('weather');
  box.innerHTML = '';
  var c = j.current;
  var now = el('div', 'wNow');
  now.appendChild(wIcon(c.weather_code, c.is_day === 1, 56));
  var t = el('div');
  t.appendChild(el('div', 't', Math.round(c.temperature_2m) + '°'));
  t.appendChild(el('div', 'd', j._city + ' · ' + wDesc(c.weather_code)));
  t.appendChild(el('div', 'd', 'Sensação ' + Math.round(c.apparent_temperature) + '° · Umidade ' + c.relative_humidity_2m + '%'));
  now.appendChild(t);
  box.appendChild(now);
  var d = j.daily;
  for (var i = 0; i < d.time.length; i++) {
    var p = d.time[i].split('-');
    var day = new Date(+p[0], +p[1] - 1, +p[2]);
    var w = el('div', 'wDay');
    w.appendChild(el('div', null, i === 0 ? 'Hoje' : DOW[day.getDay()]));
    w.appendChild(wIcon(dayIconCode(j, i), true, 32));
    var mm = el('div');
    mm.innerHTML = '<b>' + Math.round(d.temperature_2m_max[i]) + '°</b> ' + Math.round(d.temperature_2m_min[i]) + '°';
    w.appendChild(mm);
    var r = el('div', 'r'); r.innerHTML = wsvg('drop', 14) + ' ' + (d.precipitation_probability_max[i] || 0) + '%'; w.appendChild(r);
    box.appendChild(w);
  }
}

/* ================================================================ TMDB */

var GENRES = { 28: 'Ação', 12: 'Aventura', 16: 'Animação', 35: 'Comédia', 80: 'Crime', 99: 'Documentário', 18: 'Drama',
  10751: 'Família', 14: 'Fantasia', 36: 'História', 27: 'Terror', 10402: 'Música', 9648: 'Mistério', 10749: 'Romance',
  878: 'Ficção científica', 53: 'Suspense', 10752: 'Guerra', 37: 'Faroeste', 10759: 'Ação e aventura',
  10765: 'Ficção e fantasia', 10768: 'Guerra e política', 10764: 'Reality', 10762: 'Infantil', 10766: 'Novela' };

/* Ponte do Lisinho no Vercel: busca no TMDB com a chave do projeto, guardada só no painel do Vercel. */
var TMDB_PROXY = 'https://lisinho.vercel.app/api/tmdb?path=';

function tmdb(path) {
  return getJSON(TMDB_PROXY + encodeURIComponent(path));
}

function titles(j, defType) {
  var out = [];
  (j.results || []).forEach(function (o) {
    var type = o.media_type || defType;
    if ((type !== 'movie' && type !== 'tv') || !o.poster_path) return;
    var date = o.release_date || o.first_air_date || '';
    out.push({ id: o.id, type: type, title: o.title || o.name, overview: o.overview || '', poster: o.poster_path,
      backdrop: o.backdrop_path, year: date.substr(0, 4), rating: o.vote_average || 0, genres: o.genre_ids || [] });
  });
  return out;
}

var trending = [], cinema = [];

function loadMovies() {
  if (!on('movies')) return;
  return Promise.all([tmdb('trending/all/week'), tmdb('movie/now_playing?region=BR')]).then(function (r) {
    store('trending', r[0]); store('cinema', r[1]);
    trending = titles(r[0], 'movie'); cinema = titles(r[1], 'movie');
    renderMovies();
  }).catch(function (e) { console.log('tmdb', e); });
}

/* ================================================================ ESPN: futebol e NBA */

var LEAGUES = ['bra.1', 'bra.copa_do_brazil', 'conmebol.libertadores', 'conmebol.sudamericana', 'uefa.champions', 'eng.1', 'esp.1', 'ita.1'];
var football = [], nba = [];

function rank(m) { return m.state === 'in' ? 0 : m.state === 'pre' ? 1 : 2; }
function sortMatches(a) {
  a.sort(function (x, y) {
    var rx = rank(x), ry = rank(y);
    if (rx !== ry) return rx - ry;
    return rx === 2 ? y.time - x.time : x.time - y.time;
  });
  return a;
}

function parseEvents(boards, isNba) {
  var now = Date.now(), seen = {}, list = [];
  boards.forEach(function (b) {
    var league = isNba ? 'NBA' : (b.leagues && b.leagues[0] ? b.leagues[0].name : '');
    (b.events || []).forEach(function (e) {
      if (seen[e.id]) return;
      seen[e.id] = 1;
      var st = e.status || {}, type = st.type || {};
      var m = { league: league, time: Date.parse(e.date), state: type.state, clock: st.displayClock, period: st.period,
        detail: type.shortDetail || '' };
      var live = m.state === 'in';
      var back = isNba ? 14 : 6, ahead = isNba ? 48 : 168;
      if (!live && (m.time < now - back * 3600000 || m.time > now + ahead * 3600000)) return;
      e.competitions[0].competitors.forEach(function (t) {
        var side = t.homeAway === 'home' ? 'home' : 'away';
        m[side] = t.team.shortDisplayName || t.team.displayName;
        m[side + 'Logo'] = t.team.logo;
        m[side + 'Score'] = t.score;
        m[side + 'Rec'] = t.records && t.records[0] ? t.records[0].summary : '';
      });
      list.push(m);
    });
  });
  return sortMatches(list);
}

function loadFootball() {
  if (!on('football')) return;
  return Promise.all(LEAGUES.map(function (l) {
    return getJSON('https://site.api.espn.com/apis/site/v2/sports/soccer/' + l + '/scoreboard?lang=pt&region=br')
      .catch(function () { return {}; });
  })).then(function (boards) {
    store('football', boards);
    football = parseEvents(boards, false).slice(0, 20);
    renderSports();
  });
}

function usDate(ms) {
  // data no horário de Nova York (a "rodada" da NBA)
  var d = new Date(ms - 5 * 3600000);
  return d.getUTCFullYear() + pad(d.getUTCMonth() + 1) + pad(d.getUTCDate());
}

function loadNba() {
  if (!on('nba')) return;
  var base = 'https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard';
  return Promise.all([getJSON(base), getJSON(base + '?dates=' + usDate(Date.now() + 86400000)).catch(function () { return {}; })])
    .then(function (boards) { store('nba', boards); nba = parseEvents(boards, true); renderSports(); });
}

function anyLive(list) {
  var now = Date.now();
  return list.some(function (m) { return m.state === 'in' || (m.state === 'pre' && m.time - now < 20 * 60000); });
}

function when(ms) {
  var d = new Date(ms), n = new Date();
  var t = pad(d.getHours()) + ':' + pad(d.getMinutes());
  var days = Math.round((new Date(d.getFullYear(), d.getMonth(), d.getDate()) - new Date(n.getFullYear(), n.getMonth(), n.getDate())) / 86400000);
  if (days === 0) return 'HOJE ' + t;
  if (days === 1) return 'AMANHÃ ' + t;
  return DOW[d.getDay()].toUpperCase() + ' ' + pad(d.getDate()) + '/' + pad(d.getMonth() + 1) + ' ' + t;
}

function nbaClock(m) {
  var d = m.detail.toLowerCase();
  if (d.indexOf('half') >= 0) return 'INTERVALO';
  if (d.indexOf('end of') === 0) return 'FIM DO ' + (m.period > 4 ? 'TEMPO EXTRA' : m.period + 'º Q');
  return (m.period > 4 ? 'PRORROG.' : m.period + 'º Q') + ' ' + m.clock;
}

/* ================================================================ notícias (g1) */

var news = [], newsIdx = 0;

function loadNews() {
  if (!on('news')) { $('news').classList.add('hidden'); return; }
  $('news').classList.remove('hidden');
  return getText('https://g1.globo.com/rss/g1/').then(function (xml) {
    var doc = new DOMParser().parseFromString(xml, 'text/xml');
    var items = doc.getElementsByTagName('item'), out = [];
    for (var i = 0; i < items.length && out.length < 20; i++) {
      var t = items[i].getElementsByTagName('title')[0];
      var s = t ? t.textContent.trim() : '';
      if (s && s.indexOf('VÍDEOS') !== 0) out.push(s);
    }
    if (out.length) { news = out; store('news', out); showNews(); }
  }).catch(function (e) { console.log('g1', e); });
}

function showNews() {
  if (!news.length) return;
  var t = $('newsText');
  t.style.opacity = 0;
  setTimeout(function () { t.textContent = news[newsIdx % news.length]; t.style.opacity = 1; newsIdx++; }, 450);
}

/* ================================================================ apps */

/* A webOS não deixa apps de fora chamarem o listApps direto. O caminho é o canal de controle
 * remoto da própria TV (porta 3000, o mesmo dos apps de controle pelo celular): na primeira vez a TV
 * pergunta se o Lisinho pode acessar, e depois entrega a lista instalada com os ícones originais.
 * Se a pessoa recusar (ou a TV não responder), fica a lista fixa KNOWN abaixo, com os IDs
 * alternativos de cada app; se um app não existir na TV, o bloco some na primeira tentativa de abrir. */
var SSAP_MANIFEST = { manifestVersion: 1, appVersion: '1.0', appId: 'com.lisinho.lg', vendorId: 'lisinho',
  localizedAppNames: { '': 'Lisinho' }, permissions: ['READ_INSTALLED_APPS', 'LAUNCH'] };
// apps de sistema ou de manutenção que não fazem sentido em "Seus apps" (continuam nos Ajustes)
var TV_SKIP = /^(com\.lisinho\.lg|org\.webosbrew\.|com\.pirate\.)/;

function tvAppsCached() {
  try { return JSON.parse(localStorage.getItem('tv_apps')) || null; } catch (e) { return null; }
}

/** Pede à TV a lista de apps instalados (com ícones). cb(lista) ou cb(null) se não der. */
function fetchTvApps(cb) {
  var ws, done = false;
  function end(v) { if (done) return; done = true; try { ws && ws.close(); } catch (e) { } cb(v); }
  try { ws = new WebSocket('ws://127.0.0.1:3000'); } catch (e) { return end(null); }
  // tempo largo: na primeira vez a pessoa precisa aceitar a pergunta na tela
  setTimeout(function () { end(null); }, 60000);
  ws.onopen = function () {
    var p = { forcePairing: false, pairingType: 'PROMPT', manifest: SSAP_MANIFEST };
    var key = localStorage.getItem('ssap_key');
    if (key) p['client-key'] = key;
    ws.send(JSON.stringify({ type: 'register', id: 'reg', payload: p }));
  };
  ws.onmessage = function (m) {
    var d; try { d = JSON.parse(m.data); } catch (e) { return; }
    if (d.type === 'error' && d.id === 'reg') {
      localStorage.setItem('ssap_denied', '1'); // recusou: não pergunta de novo sozinho
      return end(null);
    }
    if (d.type === 'registered') {
      if (d.payload && d.payload['client-key']) localStorage.setItem('ssap_key', d.payload['client-key']);
      localStorage.removeItem('ssap_denied');
      ws.send(JSON.stringify({ type: 'request', id: 'lp', uri: 'ssap://com.webos.applicationManager/listLaunchPoints' }));
    }
    if (d.id === 'lp' && d.type !== 'registered') {
      var lp = (d.payload && d.payload.launchPoints) || [];
      if (!lp.length) return end(null);
      end(lp.map(function (a) {
        // Apps da loja da LG às vezes vêm com o ícone grande como caminho interno da TV
        // (/media/cryptofs/...), que o Lisinho não pode abrir. Endereços http (servidos pela
        // própria TV) vêm primeiro; o resto fica de reserva.
        var c = [a.extraLargeIcon, a.largeIcon, a.icon].filter(function (u, i, l) { return u && l.indexOf(u) === i; });
        var icons = c.filter(function (u) { return /^https?:/.test(u); }).concat(c.filter(function (u) { return !/^https?:/.test(u); }));
        return { id: a.id, title: a.title, icon: icons[0] || null, icons: icons,
          bg: a.bgColor || null, sys: !!a.systemApp };
      }));
    }
  };
  ws.onerror = function () { end(null); };
}

/** Atualiza a lista da TV em segundo plano; só redesenha se algo mudou.
 * force = veio do botão Atualizar (pergunta de novo mesmo se a pessoa já recusou). */
function syncTvApps(force) {
  if (!force && localStorage.getItem('ssap_denied')) return;
  fetchTvApps(function (list) {
    if (!list) return;
    var s = JSON.stringify(list);
    if (s === localStorage.getItem('tv_apps')) return;
    localStorage.setItem('tv_apps', s);
    if (organizing) return;
    loadApps(renderApps);
  });
}
var KNOWN = [
  [['com.meuiptv.app'], 'RTV', '#e53935', 1],
  [['youtube.leanback.v4'], 'YouTube', '#ff0000', 1],
  [['netflix'], 'Netflix', '#e50914', 1],
  [['amazon'], 'Prime Video', '#00a8e1', 1],
  [['com.globo.globoplay', 'globoplay', 'com.globo.globoplay.webos'], 'Globoplay', '#f23b2f', 1],
  [['com.disney.disneyplus-prod'], 'Disney+', '#0b3d91', 1],
  [['hbo-max', 'com.hbo.hbomax', 'max'], 'Max', '#002be7', 0],
  [['spotify-beehive'], 'Spotify', '#1db954', 0],
  [['br.com.saimo.tv'], 'Saimo TV', '#6a1b9a', 1],
  [['twitch.adamffdev.v1'], 'Twitch', '#9146ff', 1],
  [['com.limelight.webos'], 'Moonlight', '#37474f', 1],
  [['com.webos.app.livetv'], 'TV ao vivo', '#455a64', 1],
  [['com.webos.app.hdmi1'], 'HDMI 1', '#37474f', 1],
  [['com.webos.app.hdmi2'], 'HDMI 2', '#37474f', 0],
  [['com.webos.app.hdmi3'], 'HDMI 3', '#37474f', 0],
  [['com.webos.app.browser'], 'Navegador', '#1565c0', 1],
  [['com.webos.app.discovery'], 'LG Store', '#a50034', 1],
  [['com.palm.app.settings'], 'Configurações', '#546e7a', 1]
];
var apps = [];

function appPrefs() {
  try { return JSON.parse(localStorage.getItem('p_apps')) || {}; } catch (e) { return {}; }
}
function setAppPref(id, v) { var p = appPrefs(); p[id] = v; localStorage.setItem('p_apps', JSON.stringify(p)); }
function appShownId(id, def) { var p = appPrefs(); return p[id] != null ? !!p[id] : def; }

/* Lista de apps, nesta ordem:
 * 1) a lista que a própria TV entregou (ícones originais, sempre em dia);
 * 2) apps-data.js, a lista pessoal opcional (com ícones), se existir;
 * 3) a lista fixa KNOWN (com cores e nome). */
function appList() {
  var tv = tvAppsCached();
  if (tv && tv.length) {
    var personal = window.LISINHO_APPS && window.LISINHO_APPS.length ? window.LISINHO_APPS.map(function (a) { return a.id; }) : null;
    var list = tv.filter(function (a) { return !TV_SKIP.test(a.id); }).map(function (a) {
      // quem já tem lista pessoal continua vendo os mesmos apps; os outros aparecem nos Ajustes
      var def = personal ? personal.indexOf(a.id) >= 0 : !a.sys;
      return { ids: [a.id], id: a.id, name: a.title, icon: a.icon, icons: a.icons, color: a.bg || '#1c2433', bg: a.bg, def: def };
    });
    // entradas de TV/HDMI não vêm na lista da TV: completa com as da lista fixa
    KNOWN.forEach(function (k) {
      if (!/^com\.webos\.app\.(livetv|hdmi\d)$/.test(k[0][0])) return;
      if (list.some(function (a) { return a.id === k[0][0]; })) return;
      list.push({ ids: k[0], id: k[0][0], name: k[1], color: k[2], icon: null, def: personal ? personal.indexOf(k[0][0]) >= 0 : !!k[3] });
    });
    return list;
  }
  if (window.LISINHO_APPS && window.LISINHO_APPS.length) {
    return window.LISINHO_APPS.map(function (a) {
      return { ids: [a.id], id: a.id, name: a.title || a.name || a.id, icon: a.icon || null, color: '#1c2433', def: true };
    });
  }
  return KNOWN.map(function (k) {
    var good = localStorage.getItem('id_' + k[1]);
    var ids = good ? [good].concat(k[0].filter(function (i) { return i !== good; })) : k[0];
    return { ids: ids, id: k[0][0], name: k[1], color: k[2], icon: null, def: !!k[3] };
  });
}

function appOrder() { try { return JSON.parse(localStorage.getItem('p_apporder')) || []; } catch (e) { return []; } }
function saveOrder() { localStorage.setItem('p_apporder', JSON.stringify(apps.map(function (a) { return a.id; }))); }

function loadApps(done) {
  var list = appList().filter(function (a) { return appShownId(a.id, a.def); });
  var ord = appOrder();
  if (ord.length) {
    list.sort(function (a, b) {
      var ia = ord.indexOf(a.id), ib = ord.indexOf(b.id);
      if (ia < 0) ia = 1000; if (ib < 0) ib = 1000;
      return ia - ib;
    });
  }
  apps = list;
  if (done) done();
}

/** Abre o app; tenta os IDs alternativos; se nenhum existir, esconde o bloco. */
function openApp(a, i) {
  i = i || 0;
  luna('luna://com.webos.applicationManager/launch', { id: a.ids[i] }, function (r) {
    if (r && r.returnValue) { localStorage.setItem('id_' + a.name, a.ids[i]); return; }
    if (i + 1 < a.ids.length) return openApp(a, i + 1);
    var err = (r && r.errorText) || '';
    if (/not|exist|found|install/i.test(err)) {
      setAppPref(a.id, 0);
      toast(a.name + ' não está instalado nesta TV — tirei da lista (dá para voltar em Ajustes).', 6000);
      loadApps(renderApps);
    } else toast('Não consegui abrir ' + a.name + (err ? ': ' + err : ''));
  });
}

function launch(id) {
  var a = apps.filter(function (x) { return x.ids.indexOf(id) >= 0; })[0];
  openApp(a || { ids: [id], name: id });
}

/* ================================================================ tela principal */

var rowsBox, scroller;

function section(title, sub) {
  var r = el('div', 'row');
  var h = el('h2', null, title);
  if (sub) h.appendChild(el('small', null, sub));
  r.appendChild(h);
  var t = el('div', 'track');
  r.appendChild(t);
  r.track = t;
  return r;
}

function focusable(e, act) { e.classList.add('f'); e._act = act; return e; }

var R = {};
function buildMain() {
  scroller = el('div');
  scroller.id = 'scroller';
  var main = $('main');
  while (main.firstChild) scroller.appendChild(main.firstChild);
  main.appendChild(scroller);
  rowsBox = $('rows');

  R.apps = section('Seus apps');
  R.trend = section('Em alta na semana');
  R.cine = section('Nos cinemas');
  R.foot = section('Futebol');
  R.nba = section('NBA');
  R.opts = section('Opções');          // botões no fim da página, igual ao Fire TV
  R.opts.track.id = 'topActions';
  [R.apps, R.trend, R.cine, R.foot, R.nba, R.opts].forEach(function (r) { rowsBox.appendChild(r); });

  heroNav = focusable(el('div'), function () { var t = trending[heroIdx]; if (t) showDetail(t, false); });
  heroNav.id = 'heroNav';
  heroNav.dataset.k = 'heroNav';
  heroNav.style.display = 'none';
  $('heroText').appendChild(heroNav);

  var ta = $('topActions');
  ta.appendChild(focusable(act('⚙', 'Ajustes'), openSettings));
  ta.appendChild(focusable(act('🔄', 'Atualizar'), function () { toast('Atualizando…'); refreshAll(true); }));
  ta.appendChild(focusable(act('📺', 'TV ao vivo'), function () { launch('com.webos.app.livetv'); }));
}

/* botão da fileira "Opções" (ícone + rótulo) */
function act(icon, label) {
  var b = el('div', 'pill act');
  b.appendChild(el('span', 'ai', icon));
  b.appendChild(el('span', 'al', label));
  return b;
}

function renderApps() {
  var t = R.apps.track, key = keyOf();
  t.innerHTML = '';
  apps.forEach(function (a) {
    var c = focusable(el('div', 'app'), function () { openApp(a); });
    c.dataset.k = 'app:' + a.id;
    if (a.icon) {
      c.classList.add('hasIcon');
      if (a.bg) c.style.background = a.bg; // cor de fundo que o próprio app definiu
      var img = new Image();
      var tries = (a.icons && a.icons.length ? a.icons : [a.icon]).slice();
      img.onerror = function () {
        if (tries.length) { img.src = tries.shift(); return; }   // tenta o próximo ícone da lista
        c.classList.remove('hasIcon'); c.innerHTML = ''; c.style.background = a.color || '#1c2433'; c.textContent = a.name;
      };
      img.src = tries.shift();
      c.appendChild(img);
      c.appendChild(el('div', 'an', a.name));
    } else {
      c.style.background = a.color || '#1c2433';
      c.textContent = a.name;
    }
    t.appendChild(c);
  });
  refocus(key);
}

function posterCard(t, inCinema) {
  var c = focusable(el('div', 'poster'), function () { showDetail(t, inCinema); });
  c.dataset.k = 'm:' + t.type + t.id;
  c.style.backgroundImage = 'url(' + IMG + 'w342' + t.poster + ')';
  if (t.rating) c.appendChild(el('div', 'rt', '★ ' + t.rating.toFixed(1).replace('.', ',')));
  return c;
}

function renderMovies() {
  var key = keyOf();
  R.trend.style.display = R.cine.style.display = on('movies') ? '' : 'none';
  [[R.trend, trending, false], [R.cine, cinema, true]].forEach(function (x) {
    var t = x[0].track;
    t.innerHTML = '';
    var old = x[0].querySelector('.empty');
    if (old) old.remove();
    x[1].forEach(function (m) { t.appendChild(posterCard(m, x[2])); });
  });
  refocus(key);
  $('heroText').style.visibility = trending.length && on('movies') ? '' : 'hidden';
  if (heroNav) heroNav.style.display = trending.length && on('movies') ? '' : 'none';
  if (!heroTimer && trending.length) { showHeroAt(0); heroTimer = setInterval(nextHero, 12000); }
}

function teamLine(name, logo, score, rec, lose, showScore) {
  var d = el('div', 'team' + (lose ? ' lose' : ''));
  if (logo) { var i = new Image(); i.src = logo; d.appendChild(i); }
  d.appendChild(el('div', 'nm', name || '?'));
  if (rec) d.appendChild(el('div', 'rec', rec));
  if (showScore) d.appendChild(el('div', 'sc', score || '0'));
  return d;
}

function matchCard(m, isNba) {
  var c = focusable(el('div', 'match'), function () { });
  c.dataset.k = (isNba ? 'n:' : 'g:') + m.home + m.away + m.time;
  var h = el('div', 'mHead');
  h.appendChild(el('span', null, isNba ? '🏀 NBA' : '⚽ ' + m.league));
  var s;
  if (m.state === 'in') s = el('span', 'live', '● ' + (isNba ? nbaClock(m) : (m.detail && /half/i.test(m.detail) ? 'INTERVALO' : m.clock)));
  else if (m.state === 'post') s = el('span', null, 'FINAL');
  else s = el('span', null, when(m.time));
  h.appendChild(s);
  c.appendChild(h);
  var started = m.state !== 'pre';
  var hs = +m.homeScore, as = +m.awayScore, fin = m.state === 'post';
  var first = isNba ? 'away' : 'home', second = isNba ? 'home' : 'away';
  var sc = { home: hs, away: as };
  c.appendChild(teamLine(m[first], m[first + 'Logo'], m[first + 'Score'], isNba ? m[first + 'Rec'] : '', fin && sc[first] < sc[second], started));
  c.appendChild(teamLine(m[second], m[second + 'Logo'], m[second + 'Score'], isNba ? m[second + 'Rec'] : '', fin && sc[second] < sc[first], started));
  return c;
}

function renderSports() {
  var key = keyOf();
  [[R.foot, football, false, 'football'], [R.nba, nba, true, 'nba']].forEach(function (x) {
    var r = x[0];
    r.style.display = on(x[3]) ? '' : 'none';
    r.track.innerHTML = '';
    var old = r.querySelector('.empty');
    if (old) old.remove();
    if (!x[1].length) { r.insertBefore(el('div', 'empty', 'Nenhum jogo nos próximos dias.'), r.track); return; }
    x[1].forEach(function (m) { r.track.appendChild(matchCard(m, x[2])); });
    var live = x[1].filter(function (m) { return m.state === 'in'; }).length;
    r.querySelector('h2').innerHTML = '';
    r.querySelector('h2').appendChild(document.createTextNode(x[2] ? 'NBA' : 'Futebol'));
    if (live) r.querySelector('h2').appendChild(el('small', null, '● ' + live + ' ao vivo'));
  });
  refocus(key);
}

/* hero: arte dos filmes em alta girando ao fundo; ◀ ▶ no controle do destaque voltam e avançam */
var heroIdx = -1, heroTimer = null, heroNav = null;
function heroCount() { return Math.min(8, trending.length); }
function showHeroAt(i) {
  var n = heroCount();
  if (!n) return;
  heroIdx = ((i % n) + n) % n;
  var t = trending[heroIdx];
  var img = $('heroImg');
  img.classList.remove('on');
  $('heroTitle').textContent = t.title;
  $('heroOverview').textContent = t.overview;
  var pre = new Image();
  pre.onload = function () { if (trending[heroIdx] !== t) return; img.style.backgroundImage = 'url(' + pre.src + ')'; img.classList.add('on'); };
  pre.src = IMG + 'w1280' + (t.backdrop || t.poster);
}
function nextHero() { if (cur !== heroNav) showHeroAt(heroIdx + 1); }   // não troca enquanto a pessoa lê
function stepHero(d) {
  showHeroAt(heroIdx + d);
  clearInterval(heroTimer);
  heroTimer = setInterval(nextHero, 12000);
}

/* ================================================================ detalhe */

var providerCache = {}, detailBack = null;

function rtvQuery(t) { return t.title.split(/:| - |\(/)[0].trim(); }

function showDetail(t, inCinema) {
  detailBack = keyOf();
  var d = $('detail');
  d.innerHTML = '';
  var bd = el('div', 'bd');
  bd.style.backgroundImage = 'url(' + IMG + (t.backdrop ? 'w1280' + t.backdrop : 'w780' + t.poster) + ')';
  d.appendChild(bd);
  d.appendChild(el('div', 'sh'));
  var inn = el('div', 'in');
  var ps = el('div', 'ps');
  ps.style.backgroundImage = 'url(' + IMG + 'w500' + t.poster + ')';
  inn.appendChild(ps);
  var tx = el('div', 'tx');
  tx.appendChild(el('div', 'tag', inCinema ? 'NOS CINEMAS' : 'EM ALTA NA SEMANA'));
  tx.appendChild(el('h1', null, t.title));
  var meta = el('div', 'meta');
  var g = t.genres.map(function (i) { return GENRES[i]; }).filter(Boolean).slice(0, 3).join(', ');
  meta.innerHTML = (t.rating ? '<span class="st">★ ' + t.rating.toFixed(1).replace('.', ',') + '</span>  ·  ' : '')
    + [t.year, t.type === 'tv' ? 'Série' : 'Filme', g].filter(Boolean).join('  ·  ');
  tx.appendChild(meta);
  tx.appendChild(el('div', 'ov', t.overview || 'Sem sinopse em português.'));
  tx.appendChild(el('div', 'wl', 'ONDE ASSISTIR'));
  var pv = el('div', 'provs', 'Procurando…');
  tx.appendChild(pv);
  var btns = el('div', 'btns');
  tx.appendChild(btns);
  inn.appendChild(tx);
  d.appendChild(inn);
  d.appendChild(el('div', 'hint', 'No RTV: Filmes › Buscar… › digite "' + rtvQuery(t) + '"     ·     Voltar fecha'));
  d.classList.remove('hidden');
  detailButtons(btns, t, []);
  setFocus(btns.firstChild);

  var k = t.type + t.id;
  var got = function (list) {
    providerCache[k] = list;
    if ($('detail').classList.contains('hidden')) return;
    pv.innerHTML = '';
    if (!list.length) pv.textContent = 'Não está em nenhum streaming por assinatura no Brasil.';
    list.slice(0, 6).forEach(function (p) {
      var c = el('div', 'prov');
      if (p.logo) { var i = new Image(); i.src = p.logo; c.appendChild(i); }
      c.appendChild(el('span', null, p.name));
      pv.appendChild(c);
    });
    var focusedFirst = cur && cur.parentNode === btns && cur === btns.firstChild;
    detailButtons(btns, t, list);
    if (focusedFirst || !cur || !document.body.contains(cur)) setFocus(btns.firstChild);
  };
  if (providerCache[k]) got(providerCache[k]);
  else tmdb(t.type + '/' + t.id + '/watch/providers').then(function (j) {
    var br = j.results && j.results.BR, fr = (br && br.flatrate) || [];
    got(fr.map(function (o) { return { name: o.provider_name, logo: o.logo_path ? IMG + 'w92' + o.logo_path : null }; }));
  }).catch(function () { got([]); });
}

var PROVIDER_APPS = [
  [/netflix/i, 'netflix'], [/amazon|prime/i, 'amazon'], [/disney/i, 'com.disney.disneyplus-prod'],
  [/globoplay/i, 'com.globo.globoplay'], [/max|hbo/i, 'hbo-max'], [/youtube/i, 'youtube.leanback.v4']
];

function detailButtons(box, t, provs) {
  box.innerHTML = '';
  var hasRtv = apps.some(function (a) { return a.ids.indexOf(RTV) >= 0; });
  if (hasRtv) box.appendChild(focusable(el('div', 'btn', '▶  Abrir no RTV'), function () { openInRtv(t); }));
  var n = 0;
  provs.forEach(function (p) {
    if (n >= 2) return;
    PROVIDER_APPS.forEach(function (pa) {
      if (!pa[0].test(p.name)) return;
      var a = apps.filter(function (x) { return x.ids.indexOf(pa[1]) >= 0; })[0];
      if (a && n < 2 && !box.querySelector('[data-app="' + a.id + '"]')) {
        var b = focusable(el('div', 'btn', 'Abrir no ' + a.name), function () { closeDetail(); openApp(a); });
        b.dataset.app = a.id;
        box.appendChild(b);
        n++;
      }
    });
  });
  box.appendChild(focusable(el('div', 'btn', 'Voltar'), closeDetail));
}

function openInRtv(t) {
  var q = rtvQuery(t);
  closeDetail();
  launch(RTV);
  toast('No RTV: Filmes › Buscar… › digite "' + q + '"', 9000);
}

function closeDetail() {
  $('detail').classList.add('hidden');
  $('detail').innerHTML = '';
  refocus(detailBack);
}

/* ================================================================ ajustes */

function openSettings() {
  var s = $('settings');
  s.innerHTML = '';
  var p = el('div', 'panel');
  p.appendChild(el('h1', null, 'Ajustes'));
  p.appendChild(el('label', null, 'Cidade do clima (vazio = detectar pela internet)'));
  var city = el('input');
  city.value = pref('city', '');
  city.placeholder = 'Ex.: Belo Horizonte';
  p.appendChild(focusable(city, function () { city.focus(); }));
  var checks = el('div', 'checks');
  [['weather', 'Clima'], ['movies', 'Filmes e séries'], ['football', 'Futebol'], ['nba', 'NBA'], ['news', 'Notícias']].forEach(function (o) {
    var c = el('div', 'chk ' + (on(o[0]) ? 'on' : 'off'), o[1]);
    c.dataset.k = o[0];
    checks.appendChild(focusable(c, function () { c.classList.toggle('on'); c.classList.toggle('off'); }));
  });
  p.appendChild(checks);
  p.appendChild(el('label', null, 'Apps que aparecem em "Seus apps"'));
  var appChecks = el('div', 'checks');
  appList().forEach(function (a) {
    var c = el('div', 'chk ' + (appShownId(a.id, a.def) ? 'on' : 'off'), a.name);
    c.dataset.app = a.id;
    appChecks.appendChild(focusable(c, function () { c.classList.toggle('on'); c.classList.toggle('off'); }));
  });
  p.appendChild(appChecks);
  var btns = el('div', 'btns');
  btns.appendChild(focusable(el('div', 'btn', 'Salvar'), function () {
    try { localStorage.removeItem('p_tmdb'); } catch (e) { }
    setPref('city', city.value.trim());
    checks.querySelectorAll('.chk').forEach(function (c) { setPref(c.dataset.k, c.classList.contains('on') ? '1' : '0'); });
    appChecks.querySelectorAll('.chk').forEach(function (c) { setAppPref(c.dataset.app, c.classList.contains('on') ? 1 : 0); });
    loadApps(renderApps);
    closeSettings();
    toast('Ajustes salvos');
    refreshAll(true);
  }));
  btns.appendChild(focusable(el('div', 'btn', '↔  Organizar apps'), function () { cameFromOrganize = true; closeSettings(); enterOrganize(); }));
  btns.appendChild(focusable(el('div', 'btn', 'Cancelar'), closeSettings));
  p.appendChild(btns);
  s.appendChild(p);
  s.classList.remove('hidden');
  setFocus(btns.firstChild);
}

function closeSettings() {
  $('settings').classList.add('hidden');
  $('settings').innerHTML = '';
  setFocus(cameFromOrganize ? R.apps.track.firstChild : $('topActions').firstChild);
  cameFromOrganize = false;
}
var cameFromOrganize = false;

/* ================================================================ foco e controle remoto */

var cur = null;
var lastInTrack = new WeakMap();

function layer() {
  if (!$('settings').classList.contains('hidden')) return $('settings');
  if (!$('detail').classList.contains('hidden')) return $('detail');
  return $('main');
}

function keyOf() { return cur && cur.dataset && cur.dataset.k ? cur.dataset.k : null; }

function refocus(key) {
  if (layer() !== $('main')) return;
  var e = key ? $('main').querySelector('[data-k="' + key.replace(/"/g, '\\"') + '"]') : null;
  if (e) setFocus(e, true);
  else if (!cur || !document.body.contains(cur)) setFocus(R.apps.track.firstChild || $('topActions').firstChild, true);
}

function setFocus(e, quiet) {
  if (!e) return;
  if (cur) cur.classList.remove('focus');
  cur = e;
  e.classList.add('focus');
  var tr = e.parentNode;
  if (tr && tr.classList.contains('track')) {
    lastInTrack.set(tr, e);
    // rolagem lateral da fileira
    var x = e.offsetLeft, w = e.offsetWidth, shift = tr._shift || 0;
    var view = 1920 - 72;
    if (x - shift + w > view) shift = x + w - view;
    if (x - shift < 72) shift = Math.max(0, x - 72);
    tr._shift = shift;
    tr.style.transform = 'translateX(' + (-shift) + 'px)';
    // rolagem vertical da tela principal
    if (layer() === $('main')) {
      var row = tr.parentNode, top = row.offsetTop;
      var y = row === R.apps ? 0 : Math.max(0, top - 430);
      var max = Math.max(0, scroller.scrollHeight - 1010);
      scroller.style.transform = 'translateY(' + (-Math.min(y, max)) + 'px)';
    }
  } else if (e.parentNode && (e.parentNode.id === 'topActions' || e.id === 'heroNav') && layer() === $('main')) {
    scroller.style.transform = 'translateY(0)';
  }
}

function center(r) { return { x: r.left + r.width / 2, y: r.top + r.height / 2 }; }

function move(dir) {
  if (!cur || !document.body.contains(cur)) { refocus(null); return; }
  var all = Array.prototype.slice.call(layer().querySelectorAll('.f')).filter(function (e) { return e.offsetParent && e !== cur; });
  var a = cur.getBoundingClientRect(), ca = center(a), best = null, bestScore = 1e9;
  all.forEach(function (e) {
    var b = e.getBoundingClientRect(), cb = center(b), dx = cb.x - ca.x, dy = cb.y - ca.y, score;
    if (dir === 'left' || dir === 'right') {
      if (dir === 'left' ? dx >= -5 : dx <= 5) return;
      if (b.bottom <= a.top + 5 || b.top >= a.bottom - 5) return; // tem que estar na mesma linha
      score = Math.abs(dx) + Math.abs(dy) * 3;
    } else {
      if (dir === 'up' ? b.bottom > a.top + 5 : b.top < a.bottom - 5) return;
      score = Math.abs(dy) * 4 + Math.abs(dx);
    }
    if (score < bestScore) { bestScore = score; best = e; }
  });
  if (!best) return;
  if ((dir === 'up' || dir === 'down') && best.parentNode && best.parentNode.classList.contains('track') && best.parentNode !== cur.parentNode) {
    var mem = lastInTrack.get(best.parentNode);
    if (mem && document.body.contains(mem)) best = mem;
  }
  setFocus(best);
}

function back() {
  if (document.activeElement && document.activeElement.tagName === 'INPUT') { document.activeElement.blur(); return; }
  if (!$('settings').classList.contains('hidden')) { closeSettings(); return; }
  if (!$('detail').classList.contains('hidden')) { closeDetail(); return; }
  setFocus(R.apps.track.firstChild || $('topActions').firstChild);
}

/* ---------------- modo organizar (arrastar apps) ---------------- */
var organizing = false, grabbed = null;

function enterOrganize() {
  organizing = true; grabbed = null;
  document.body.classList.add('organizing');
  var h = $('orgHint');
  h.innerHTML = 'Organizar apps — <b>OK</b> pega e solta o app · <b>◄ ►</b> movem · <b>Voltar</b> salva e sai';
  h.classList.remove('hidden');
  setFocus(R.apps.track.firstChild);
}

function exitOrganize() {
  if (grabbed) { grabbed.classList.remove('grabbed'); grabbed = null; }
  organizing = false;
  document.body.classList.remove('organizing');
  $('orgHint').classList.add('hidden');
  saveOrder();
  toast('Ordem dos apps salva');
}

function moveGrabbed(delta) {
  var id = grabbed.dataset.k.replace('app:', '');
  var idx = -1;
  for (var i = 0; i < apps.length; i++) { if (apps[i].id === id) { idx = i; break; } }
  var ni = idx + delta;
  if (idx < 0 || ni < 0 || ni >= apps.length) return;
  var tmp = apps[idx]; apps[idx] = apps[ni]; apps[ni] = tmp;
  renderApps();
  var sel = R.apps.track.querySelector('[data-k="app:' + id.replace(/"/g, '\\"') + '"]');
  if (sel) { setFocus(sel); grabbed = sel; sel.classList.add('grabbed'); }
}

function organizeKey(k) {
  if (k === 13) {
    if (grabbed) { grabbed.classList.remove('grabbed'); grabbed = null; }
    else if (cur && cur.parentNode === R.apps.track) { grabbed = cur; grabbed.classList.add('grabbed'); }
    return true;
  }
  if (k === 37 || k === 39) {
    if (grabbed) moveGrabbed(k === 37 ? -1 : 1);
    else move(k === 37 ? 'left' : 'right');
    return true;
  }
  if (k === 38 || k === 40) { if (!grabbed) exitOrganize(); return true; }
  if (k === 461 || k === 27 || k === 8) { exitOrganize(); return true; }
  return false;
}

document.addEventListener('keydown', function (ev) {
  var k = ev.keyCode;
  var typing = document.activeElement && document.activeElement.tagName === 'INPUT';
  if (typing && (k === 37 || k === 39 || (k >= 48 && k <= 90) || k === 8)) return; // teclado da TV cuida
  if (typing && k === 13) { document.activeElement.blur(); ev.preventDefault(); return; }
  if (typing && (k === 38 || k === 40)) document.activeElement.blur();
  if (organizing) { if (organizeKey(k)) { ev.preventDefault(); return; } }
  if ((k === 37 || k === 39) && cur === heroNav && heroNav) { stepHero(k === 37 ? -1 : 1); ev.preventDefault(); return; }
  if (k === 37) move('left');
  else if (k === 38) move('up');
  else if (k === 39) move('right');
  else if (k === 40) move('down');
  else if (k === 13) { if (cur && cur._act) cur._act(); }
  else if (k === 461 || k === 27 || k === 8) back();
  else return;
  ev.preventDefault();
});

// Magic Remote (ponteiro)
document.addEventListener('mouseover', function (ev) {
  var e = ev.target.closest && ev.target.closest('.f');
  if (e && layer().contains(e) && e !== cur) setFocus(e, true);
});
document.addEventListener('click', function (ev) {
  var e = ev.target.closest && ev.target.closest('.f');
  if (e && layer().contains(e) && e._act) { setFocus(e, true); e._act(); }
});

/* ================================================================ ciclo de atualização */

var last = {};
function due(k, ms, force) {
  if (force || !last[k] || Date.now() - last[k] > ms) { last[k] = Date.now(); return true; }
  return false;
}

var oldAppsTried = false;
function refreshAll(force) {
  if (due('weather', 30 * 60000, force)) loadWeather();
  if (due('movies', 6 * 3600000, force)) { if (!on('movies')) renderMovies(); else loadMovies(); }
  if (due('football', anyLive(football) ? 2 * 60000 : 15 * 60000, force)) { if (on('football')) loadFootball(); else renderSports(); }
  if (due('nba', anyLive(nba) ? 2 * 60000 : 15 * 60000, force)) { if (on('nba')) loadNba(); else renderSports(); }
  if (due('news', 20 * 60000, force)) loadNews();
  // lista guardada no formato antigo (sem os ícones de reserva): busca de novo já
  var old = !oldAppsTried && (tvAppsCached() || []).some(function (a) { return !a.icons; });
  if (old) oldAppsTried = true;
  if (due('tvapps', 6 * 3600000, force) || old) syncTvApps(force);
}

function fromCache() {
  var c;
  if ((c = cached('weather')) && on('weather')) renderWeather(c.v);
  if ((c = cached('trending'))) trending = titles(c.v, 'movie');
  if ((c = cached('cinema'))) cinema = titles(c.v, 'movie');
  renderMovies();
  if ((c = cached('football'))) football = parseEvents(c.v, false).slice(0, 20);
  if ((c = cached('nba'))) nba = parseEvents(c.v, true);
  renderSports();
  if ((c = cached('news'))) { news = c.v; showNews(); }
}

/* ================================================================ atualização pela última Release */

var updPending = false, lastKey = Date.now();
document.addEventListener('keydown', function () { lastKey = Date.now(); }, true);
function vcmp(a, b) {
  a = String(a || '0').split('.'); b = String(b || '0').split('.');
  for (var i = 0; i < Math.max(a.length, b.length); i++) { var d = (+a[i] || 0) - (+b[i] || 0); if (d) return d > 0 ? 1 : -1; }
  return 0;
}
function checkUpdate() {
  var boot = window.LISINHO_BOOT;
  if (!boot || updPending) return;
  getJSON('https://api.github.com/repos/littlerogger/lisinho-tv/releases/latest').then(function (rel) {
    return getJSON('https://raw.githubusercontent.com/littlerogger/lisinho-tv/' + rel.tag_name + '/webos/app/appinfo.json');
  }).then(function (info) {
    if (vcmp(info.version, boot.v) > 0) updPending = true;
  }).catch(function () { });
}
setInterval(function () {
  var busy = !$('settings').classList.contains('hidden') || !$('detail').classList.contains('hidden') || organizing;
  if (updPending && !busy && Date.now() - lastKey > 2 * 60000) location.reload();
}, 30000);

function init() {
  if (pref('fresh', '') === '') { setPref('fresh', '0'); }
  buildMain();
  tick();
  setInterval(tick, 10000);
  fromCache();
  loadApps(function () { renderApps(); setFocus(R.apps.track.firstChild || $('topActions').firstChild, true); });
  refreshAll(true);
  setInterval(function () { refreshAll(false); }, 60000);
  setInterval(showNews, 8000);
  // ao voltar para o app (ex.: depois de fechar o RTV), atualiza o que estiver vencido
  document.addEventListener('visibilitychange', function () { if (!document.hidden) refreshAll(false); });
  // atualização: o carregador (index.html) só confere ao abrir; como a tela inicial quase nunca fecha,
  // o próprio app confere a cada 30 min e ao voltar para a tela, e recarrega quando ninguém está usando
  setInterval(checkUpdate, 30 * 60000);
  document.addEventListener('visibilitychange', function () { if (!document.hidden) checkUpdate(); });
  setTimeout(checkUpdate, 60000);
  document.addEventListener('webOSRelaunch', function () { if (!$('detail').classList.contains('hidden')) closeDetail(); });
}

init();
