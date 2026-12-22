/* Lisinho para LG webOS: clima, filmes (TMDB), futebol e NBA (ESPN), notícias (g1) e seus apps.
 * Feito para o navegador da webOS 6 (Chrome 79): nada de ?. / ?? nem CSS gap/inset. */
'use strict';

var SERVICE = 'luna://com.lisinho.lg.service';
var IMG = 'https://image.tmdb.org/t/p/';
var RTV = 'com.meuiptv.app';
var YOUTUBE = 'youtube.leanback.v4';
var $ = function (id) { return document.getElementById(id); };

/* ================================================================ utilidades */

function el(tag, cls, text) {
  var e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text != null) e.textContent = text;
  return e;
}
/** add(pai, filho, filho...): ignora vazios e devolve o pai. */
function add(p) {
  for (var i = 1; i < arguments.length; i++) if (arguments[i]) p.appendChild(arguments[i]);
  return p;
}
function pad(n) { return (n < 10 ? '0' : '') + n; }
function cap(s) { return s.charAt(0).toUpperCase() + s.slice(1); }
function clamp(v, a, b) { return Math.max(a, Math.min(b, v)); }
var DOW = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'];
var DOW_LONG = ['domingo', 'segunda-feira', 'terça-feira', 'quarta-feira', 'quinta-feira', 'sexta-feira', 'sábado'];
var MON = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro'];

function store(k, v) { try { localStorage.setItem(k, JSON.stringify({ t: Date.now(), v: v })); } catch (e) { } }
function cached(k) { try { var o = JSON.parse(localStorage.getItem(k)); return o || null; } catch (e) { return null; } }
function pref(k, d) { var v = localStorage.getItem('p_' + k); return v == null ? d : v; }
function setPref(k, v) { try { localStorage.setItem('p_' + k, v); } catch (e) { } }
function readList(k) { try { var v = JSON.parse(localStorage.getItem(k)); return Array.isArray(v) ? v : []; } catch (e) { return []; } }
function on(k) { return pref(k, '1') === '1'; }

function luna(uri, params, cb) {
  try {
    var b = new PalmServiceBridge();
    b.onservicecallback = function (m) { try { cb && cb(JSON.parse(m)); } catch (e) { } };
    b.call(uri, JSON.stringify(params || {}));
    return b;
  } catch (e) { cb && cb({ returnValue: false, errorText: String(e) }); return null; }
}

function getJSON(url) {
  return fetch(url, { headers: { Accept: 'application/json' } }).then(function (r) {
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

/* ================================================================ ícones */

/* UI_SVG: gerado por tools/icones_clima.py (mesmos desenhos do Fire TV) */
var UI_SVG = {
  play: '<path d="M6.5 3.8v16.4a.8.8 0 0 0 1.2.7l13-8.2a.8.8 0 0 0 0-1.4l-13-8.2a.8.8 0 0 0-1.2.7z" fill="currentColor"/>',
  plus: '<path d="M12 4.5v15M4.5 12h15" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>',
  check: '<path d="M4.5 12.8l5 5L19.8 7" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>',
  star: '<path d="M12 2.5l2.9 6.1 6.6.9-4.8 4.6 1.2 6.6L12 17.5l-5.9 3.2 1.2-6.6L2.5 9.5l6.6-.9z" fill="currentColor"/>',
  info: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"/><path d="M12 11v5.6M12 7.4v.1" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>',
  back: '<path d="M10.5 5.5L4 12l6.5 6.5M4.5 12H20" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"/>',
  gear: '<circle cx="9" cy="7.5" r="2.6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><circle cx="15" cy="16.5" r="2.6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M3 7.5h3.4M11.6 7.5h9.4M3 16.5h9.4M17.6 16.5h3.4" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  refresh: '<path d="M20 12a8 8 0 1 1-2.6-5.9M20 3.5v4.2h-4.2" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>',
  tv: '<path d="M3.5 6.5h17v11h-17zM8.5 21h7" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"/>',
  home: '<path d="M3.5 11.5L12 4l8.5 7.5M6 10v9.5h12V10" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>',
  rows: '<path d="M4 6.5h16M4 12h16M4 17.5h10" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>',
  grid: '<path d="M4.5 4.5h5.5v5.5H4.5zM14 4.5h5.5v5.5H14zM4.5 14h5.5v5.5H4.5zM14 14h5.5v5.5H14z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  ball: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M12 7.6l4 2.9-1.5 4.7h-5L8 10.5zM12 7.6V3.2M16 10.5l4.3-1.4M14.5 15.2l2.7 3.8M9.5 15.2l-2.7 3.8M8 10.5L3.7 9.1" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/>',
  basket: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M3 12h18M12 3v18M5.8 5.6c3.4 3.6 3.4 9.2 0 12.8M18.2 5.6c-3.4 3.6-3.4 9.2 0 12.8" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/>',
  news: '<path d="M4 5h13v14H5.5A1.5 1.5 0 0 1 4 17.5zM17 9h3v8.5a1.5 1.5 0 0 1-3 0M7.5 9h6M7.5 12.5h6M7.5 16h3.5" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"/>',
  pin: '<path d="M12 2.5a7 7 0 0 0-7 7c0 5 7 12 7 12s7-7 7-12a7 7 0 0 0-7-7zm0 9.6a2.6 2.6 0 1 1 0-5.2 2.6 2.6 0 0 1 0 5.2z" fill="currentColor"/>',
  moonui: '<path d="M15.5 3.5a8.5 8.5 0 1 0 5 13.6A7 7 0 0 1 15.5 3.5z" fill="currentColor"/>',
  bolt: '<path d="M13.5 2.5L5 13.5h6l-1.5 8L19 10h-6.2z" fill="currentColor"/>',
  eye: '<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><circle cx="12" cy="12" r="2.8" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  right: '<path d="M9 5l7 7-7 7" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>',
  wind: '<path d="M3 9h11a2.8 2.8 0 1 0-2.8-2.8M3 13.5h15a2.8 2.8 0 1 1-2.8 2.8M3 18h7" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  sunrise: '<path d="M3 19h18M6.5 15.5a5.5 5.5 0 0 1 11 0M12 3v4.5M9.3 5.6L12 3l2.7 2.6M4 11l1.6 1M20 11l-1.6 1" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  sunset: '<path d="M3 19h18M6.5 15.5a5.5 5.5 0 0 1 11 0M12 3v4.5M9.3 5L12 7.6 14.7 5M4 11l1.6 1M20 11l-1.6 1" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  goal: '<circle cx="12" cy="12" r="7" fill="currentColor"/>'
};
/* /UI_SVG */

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


function svg(set, name, size) {
  return '<svg viewBox="0 0 24 24" width="' + size + '" height="' + size + '">' + (set[name] || '') + '</svg>';
}
/** Ícone da interface (pega a cor do texto em volta). */
function ic(name, size) { var e = el('i', 'ic'); e.innerHTML = svg(UI_SVG, name, size || 28); return e; }
/** Ícone colorido do clima. */
function wic(name, size) { var e = el('i', 'ic'); e.innerHTML = svg(WEATHER_SVG, name, size || 28); return e; }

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


/* ================================================================ clima (Open-Meteo) */

var weather = null;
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


function loadWeather(failed) {
  if (!on('weather')) { renderWeather(); return; }
  return getLoc().then(function (l) {
    return getJSON('https://api.open-meteo.com/v1/forecast?latitude=' + l.lat.toFixed(4) + '&longitude=' + l.lon.toFixed(4)
      + '&current=temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m,wind_speed_10m'
      + '&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,sunrise,sunset,uv_index_max'
      + '&hourly=weather_code,temperature_2m,precipitation_probability,is_day&timezone=auto&forecast_days=7')
      .then(function (j) { j._city = l.name; store('weather', j); weather = j; renderWeather(); renderNow(); });
  }).catch(function (e) { console.log('clima', e); if (failed) failed(); });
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


/** Próximas horas a partir de agora: [{ h, t, code, day, rain }]. */
function nextHours(j, n) {
  var h = j.hourly, out = [];
  if (!h || !h.temperature_2m) return out;
  var from = (j.current.time || '').substr(0, 13);
  for (var i = 0; i < h.time.length && out.length < n; i++) {
    if (h.time[i].substr(0, 13) < from) continue;
    out.push({ h: +h.time[i].substr(11, 2), t: Math.round(h.temperature_2m[i]), code: h.weather_code[i],
      day: !h.is_day || h.is_day[i] === 1, rain: h.precipitation_probability ? (h.precipitation_probability[i] || 0) : 0 });
  }
  return out;
}

/** Vai chover nas próximas horas? (só avisa se agora não estiver chovendo) */
function rainSoon(j) {
  if (!j || !j.current || j.current.weather_code >= 51) return null;
  return nextHours(j, 9).filter(function (x, i) { return i > 0 && x.code >= 51 && x.rain >= 60; })[0] || null;
}

function dayName(iso, i, long) {
  if (i === 0) return 'Hoje';
  if (i === 1 && long) return 'Amanhã';
  var p = iso.split('-');
  var d = new Date(+p[0], +p[1] - 1, +p[2]).getDay();
  return long ? cap(DOW_LONG[d].replace('-feira', '')) : DOW[d];
}

/** Clima em uma linha, no canto de cima. Aperta OK para abrir a previsão completa. */
function renderWeather() {
  var b = $('weather');
  b.innerHTML = '';
  b.classList.toggle('hidden', !on('weather') || !weather);
  if (!weather) return;
  var c = weather.current, d = weather.daily;
  var side = el('div', 'wSide');
  add(side, el('div', null, weather._city));
  if (d.time[1]) add(side, el('div', 'mu', 'Amanhã ' + Math.round(d.temperature_2m_max[1]) + '° e ' + Math.round(d.temperature_2m_min[1]) + '°'));
  add(b, wic(wIconName(c.weather_code, c.is_day === 1), 60), el('div', 'wT', Math.round(c.temperature_2m) + '°'), side);
}

function openWeather() {
  if (!weather) return;
  var j = weather, c = j.current, d = j.daily;
  var o = openOverlay('wx');
  var now = el('div', 'wxNow');
  var tx = el('div');
  add(tx, el('h1', null, wDesc(c.weather_code) || 'Agora'),
    el('p', null, j._city + ', sensação de ' + Math.round(c.apparent_temperature) + '°, umidade de ' + c.relative_humidity_2m + '%'));
  add(now, wic(wIconName(c.weather_code, c.is_day === 1), 190), el('div', 'wxT', Math.round(c.temperature_2m) + '°'), tx);
  add(o.el, now);

  var hs = nextHours(j, 13);
  if (hs.length) {
    var hr = el('div', 'wxHours');
    hs[0].t = Math.round(c.temperature_2m);   // "Agora" igual ao número grande
    hs.forEach(function (x, i) {
      var r = el('div', 'rn' + (x.rain >= 20 ? '' : ' dim'), x.rain + '%');
      add(hr, add(el('div'), el('div', 'mu', i ? pad(x.h) + 'h' : 'Agora'), wic(wIconName(x.code, x.day), 52), el('b', null, x.t + '°'), r));
    });
    add(o.el, hr);
  }
  var days = el('div', 'wxDays');
  var lo = Math.min.apply(null, d.temperature_2m_min), hi = Math.max.apply(null, d.temperature_2m_max), span = Math.max(1, hi - lo);
  d.time.forEach(function (t, i) {
    var bar = el('div', 'wxBar'), fill = el('i');
    fill.style.left = (d.temperature_2m_min[i] - lo) / span * 100 + '%';
    fill.style.right = (hi - d.temperature_2m_max[i]) / span * 100 + '%';
    add(bar, fill);
    var rain = d.precipitation_probability_max[i] || 0;
    var rn = el('span', 'rn' + (rain >= 20 ? '' : ' dim'));
    add(rn, wic('drop', 24), document.createTextNode(rain + '%'));
    add(days, add(el('div', 'wxDay'), el('span', 'dn', dayName(t, i, true)), wic(wIconName(dayIconCode(j, i), true), 46), rn,
      el('span', 'mn', Math.round(d.temperature_2m_min[i]) + '°'), bar, el('b', null, Math.round(d.temperature_2m_max[i]) + '°')));
  });
  add(o.el, days);
  var ex = el('div', 'wxExtra');
  function fact(icon, k, v) { add(ex, add(el('div'), ic(icon, 44), add(el('div'), el('div', 'mu', k), el('b', null, v)))); }
  if (d.sunrise) { fact('sunrise', 'Sol nasce', d.sunrise[0].substr(11, 5)); fact('sunset', 'Sol se põe', d.sunset[0].substr(11, 5)); }
  if (c.wind_speed_10m != null) fact('wind', 'Vento', Math.round(c.wind_speed_10m) + ' km/h');
  if (d.uv_index_max) { var uv = Math.round(d.uv_index_max[0]); fact('star', 'Índice UV', uv + (uv >= 8 ? ', muito alto' : uv >= 6 ? ', alto' : uv >= 3 ? ', moderado' : ', baixo')); }
  add(o.el, ex, add(el('div', 'btns'), button('back', 'Voltar', closeOverlay)));
  o.start();
}

/* ================================================================ filmes e séries (TMDB) */

var GENRES = { 28: 'Ação', 12: 'Aventura', 16: 'Animação', 35: 'Comédia', 80: 'Crime', 99: 'Documentário', 18: 'Drama',
  10751: 'Família', 14: 'Fantasia', 36: 'História', 27: 'Terror', 10402: 'Música', 9648: 'Mistério', 10749: 'Romance',
  878: 'Ficção científica', 53: 'Suspense', 10752: 'Guerra', 37: 'Faroeste', 10759: 'Ação e aventura',
  10765: 'Ficção e fantasia', 10768: 'Guerra e política', 10764: 'Reality', 10762: 'Infantil', 10766: 'Novela' };

/* Ponte do Lisinho no Vercel: busca no TMDB com a chave do projeto, guardada só no painel do Vercel. */
var TMDB_PROXY = 'https://lisinho.vercel.app/api/tmdb?path=';
function tmdb(path) { return getJSON(TMDB_PROXY + encodeURIComponent(path)); }

function titles(j, defType) {
  var out = [];
  (j.results || []).forEach(function (o) {
    var type = o.media_type || defType;
    if ((type !== 'movie' && type !== 'tv') || !o.poster_path) return;
    var date = o.release_date || o.first_air_date || '';
    out.push({ id: o.id, type: type, title: o.title || o.name, original: o.original_title || o.original_name || '', overview: o.overview || '', poster: o.poster_path,
      backdrop: o.backdrop_path, year: date.substr(0, 4), rating: o.vote_average || 0, genres: o.genre_ids || [] });
  });
  return out;
}
function tkey(t) { return t.type + t.id; }

var trending = [], cinema = [], myList = readList('mylist');
function top10() { return trending.slice(0, 10); }
/** "Nos cinemas" sem repetir o que já está no Top 10. */
function cinemaOnly() {
  var seen = {};
  if (on('row_trend')) top10().forEach(function (t) { seen[tkey(t)] = 1; });
  return cinema.filter(function (t) { return !seen[tkey(t)]; });
}
function inCinema(t) { return cinema.some(function (x) { return tkey(x) === tkey(t); }); }
function topPlace(t) { for (var i = 0; i < Math.min(10, trending.length); i++) if (tkey(trending[i]) === tkey(t)) return i + 1; return 0; }

function loadMovies() {
  return Promise.all([tmdb('trending/all/week'), tmdb('movie/now_playing?region=BR')]).then(function (r) {
    trending = titles(r[0], 'movie'); cinema = titles(r[1], 'movie');
    store('trending', { results: r[0].results }); store('cinema', { results: r[1].results });
    renderMovies();
  }).catch(function (e) { console.log('tmdb', e); });
}

/* ---------------- streamings: junta "Paramount Plus Premium", "Paramount+ Amazon Channel"... em um só */
var BRANDS = [[/paramount/i, 'Paramount+'], [/netflix/i, 'Netflix'], [/disney/i, 'Disney+'], [/\bmax\b|hbo/i, 'HBO Max'],
  [/globoplay/i, 'Globoplay'], [/apple tv/i, 'Apple TV+'], [/prime video/i, 'Prime Video'], [/telecine/i, 'Telecine'],
  [/claro/i, 'Claro tv+'], [/crunchyroll/i, 'Crunchyroll'], [/looke/i, 'Looke'], [/mubi/i, 'MUBI'], [/universal/i, 'Universal+']];
function mergeProviders(list) {
  var out = [], by = {};
  (list || []).forEach(function (o) {
    var raw = o.provider_name || '', via = /amazon channel/i.test(raw) ? 'Prime Video' : /apple tv channel/i.test(raw) ? 'Apple TV' : '';
    var base = raw.replace(/\s*(amazon|apple tv|roku|claro)\s+channel\s*$/i, '').replace(/\s*(standard|basic|premium|b[aá]sico|padr[aã]o)?\s*(with ads|com an[uú]ncios)\s*$/i, '').trim();
    for (var i = 0; i < BRANDS.length; i++) if (BRANDS[i][0].test(base)) { base = BRANDS[i][1]; break; }
    if (by[base]) { if (!via) { by[base].via = ''; by[base].logo = o.logo_path || by[base].logo; } return; }
    out.push(by[base] = { name: base, via: via, logo: o.logo_path });
  });
  return out;
}

/** Ficha completa do título: duração, elenco, logo, trailer, parecidos e onde assistir. Guarda em memória. */
var fichas = {};
function ficha(t) {
  var k = tkey(t);
  if (fichas[k]) return fichas[k];
  var p = tmdb(t.type + '/' + t.id).then(function (d) {
    return { runtime: d.runtime || 0, seasons: d.seasons || 0, age: d.age || '', director: d.director || '', cast: d.cast || [],
      logo: d.logo && d.logo.path ? d.logo : null, trailer: d.trailer || null,
      similar: titles({ results: d.similar || [] }, t.type), provs: mergeProviders(d.providers) };
  }).catch(function () {   // a ponte antiga só sabe responder "onde assistir"
    return tmdb(t.type + '/' + t.id + '/watch/providers').then(function (j) {
      var br = (j.results && j.results.BR) || {};
      return { cast: [], similar: [], provs: mergeProviders(br.flatrate) };
    }).catch(function () { delete fichas[k]; return { cast: [], similar: [], provs: [], failed: true }; });
  }).then(function (f) { p.now = f; return f; });
  return (fichas[k] = p);
}

function rating(t) { return t.rating ? t.rating.toFixed(1).replace('.', ',') : ''; }
function duration(f) {
  if (!f) return '';
  if (f.seasons) return f.seasons + (f.seasons > 1 ? ' temporadas' : ' temporada');
  var m = f.runtime;
  if (!m) return '';
  return m < 60 ? m + ' min' : Math.floor(m / 60) + 'h' + (m % 60 ? pad(m % 60) : '');
}
function genreText(t, n) {
  var g = t.genres.map(function (i) { return GENRES[i]; }).filter(Boolean).slice(0, n || 2);
  return g.map(function (x, i) { return i ? x.toLowerCase() : x; }).join(' e ');
}
/** Linha de dados: nota, ano, duração, gênero, classificação, selo. */
function metaLine(t, f, badge) {
  var m = el('div', 'meta');
  if (t.rating) add(m, add(el('b', 'gold'), ic('star', 26), document.createTextNode(rating(t))));
  if (f && f.age) add(m, el('span', 'age a' + (f.age === 'L' ? 'L' : f.age), f.age));
  [t.type === 'tv' ? 'Série' + (t.year ? ', ' + t.year : '') : t.year, duration(f), genreText(t)].forEach(function (s) { if (s) add(m, el('span', null, s)); });
  if (badge) add(m, el('span', 'badge', badge));
  return m;
}
/** Logo oficial do filme no lugar do texto; se não houver logo, o nome. */
function titleArt(t, f, cls) {
  var h = el('h1', cls || null, t.title);
  if (t.title.length > 22) h.classList.add('long');
  if (t.title.length > 46) h.classList.add('xlong');
  if (!f || !f.logo) return h;
  var w = el('div', 'logo'), i = new Image();
  i.alt = t.title;
  i.onload = function () { if (h.parentNode) h.parentNode.replaceChild(w, h); };
  i.src = IMG + 'w500' + f.logo.path;
  add(w, i);
  return h;
}

function inList(t) { return myList.some(function (x) { return tkey(x) === tkey(t); }); }
function toggleList(t) {
  var had = inList(t);
  if (had) myList = myList.filter(function (x) { return tkey(x) !== tkey(t); });
  else myList.unshift(t);
  myList = myList.slice(0, 60);
  try { localStorage.setItem('mylist', JSON.stringify(myList)); } catch (e) { }
  toast(had ? 'Saiu da sua lista' : 'Guardado na sua lista');
  renderMyList();
  return !had;
}
function listButton(t) {
  var b = button(inList(t) ? 'check' : 'plus', inList(t) ? 'Na minha lista' : 'Minha lista', function () {
    var is = toggleList(t);
    b.innerHTML = '';
    add(b, ic(is ? 'check' : 'plus', 28), el('span', null, is ? 'Na minha lista' : 'Minha lista'));
  });
  b.dataset.k = 'b:lista';
  return b;
}

function openTrailer(key) {
  luna('luna://com.webos.applicationManager/launch', { id: YOUTUBE, params: { contentTarget: 'https://www.youtube.com/tv?v=' + key } }, function (r) {
    if (!r || !r.returnValue) toast('Não consegui abrir o trailer no YouTube.');
  });
}

/* ================================================================ esportes (ESPN) */

var ESPN = 'https://site.api.espn.com/apis/site/v2/sports/';
var LEAGUES = ['bra.1', 'bra.copa_do_brazil', 'conmebol.libertadores', 'conmebol.sudamericana', 'uefa.champions', 'eng.1', 'esp.1', 'ita.1'];
/* times para escolher em "Meus times": [id na ESPN, nome, sigla, cor, cor 2] */
var TEAMS = {
  A: [[3458, 'Athletico-PR', 'cap', 'D80518', 'C60000'], [7632, 'Atlético-MG', 'cam', '000000', 'fafafc'], [9967, 'Bahia', 'bah', 'C60000', '0093EC'], [6086, 'Botafogo', 'bot', '000000', 'fafafc'], [9318, 'Chapecoense', 'cha', '417505', 'fafafc'], [874, 'Corinthians', 'cor', '000000', 'fafafc'], [3456, 'Coritiba', 'cfc', '417505', 'fafafc'], [2022, 'Cruzeiro', 'cru', '0093EC', 'fafafc'], [819, 'Flamengo', 'fla', 'C60000', '000000'], [3445, 'Fluminense', 'flu', '7E0202', '417505'], [6273, 'Grêmio', 'gre', '0093EC', '000000'], [1936, 'Internacional', 'int', 'C60000', '000000'], [9169, 'Mirassol', 'mir', 'FEDC00', '417505'], [2029, 'Palmeiras', 'pal', '417505', 'fafafc'], [6079, 'Bragantino', 'bra', '000000', 'fafafc'], [4936, 'Remo', 'remo', '265891', 'fafafa'], [2674, 'Santos', 'san', '000000', 'fafafc'], [2026, 'São Paulo', 'sao', 'C60000', '000000'], [3454, 'Vasco', 'vas', '000000', 'fafafc'], [3457, 'Vitória', 'vit', 'C6101C', 'C60000']],
  B: [[6154, 'América-MG', 'amg', '417505', 'fafafc'], [20851, 'Athletic', 'acmg', '000000', 'FFFFFF'], [10357, 'Atlético-GO', 'ago', 'FF0000', 'C60000'], [9966, 'Avaí', 'ava', '0093EC', 'fafafc'], [10281, 'Botafogo-SP', 'bfc', '000000', 'C60000'], [9970, 'CRB', 'crb', 'C60000', 'fafafc'], [9969, 'Ceará', 'cea', '010101', 'fafafc'], [9971, 'Criciúma', 'cri', 'F8E71C', '000000'], [17313, 'Cuiabá', 'cui', '004526', 'FFD65A'], [6272, 'Fortaleza', 'for', '26324a', '26324a'], [3395, 'Goiás', 'goi', '417505', 'fafafc'], [6270, 'Juventude', 'juv', '417505', 'fafafc'], [17333, 'Londrina', 'lon', '0093EC', 'fafafc'], [18127, 'Novorizontino', 'nov', '000000', 'FFD704'], [7633, 'Náutico', 'nau', 'C60000', 'fafafc'], [18187, 'Operário PR', 'ope', '000000', 'C60000'], [3459, 'Ponte Preta', 'pon', '000000', 'fafafc'], [7635, 'Sport', 'spo', 'C60000', '000000'], [11268, 'São Bernardo', 'ber', 'FFD700', '000000'], [9973, 'Vila Nova', 'vil', 'C60000', 'fafafc']],
  N: [[1, 'Hawks', 'atl', 'c8102e', 'fdb927'], [2, 'Celtics', 'bos', '008348', 'ffffff'], [17, 'Nets', 'bkn', '000000', 'ffffff'], [30, 'Hornets', 'cha', '008ca8', '1d1060'], [4, 'Bulls', 'chi', 'ce1141', '000000'], [5, 'Cavaliers', 'cle', '860038', 'bc945c'], [6, 'Mavericks', 'dal', '0064b1', 'bbc4ca'], [7, 'Nuggets', 'den', '0e2240', 'fec524'], [8, 'Pistons', 'det', '1d428a', 'c8102e'], [9, 'Warriors', 'gs', 'fdb927', '1d428a'], [10, 'Rockets', 'hou', 'ce0e2d', '000000'], [11, 'Pacers', 'ind', '0c2340', 'ffd520'], [12, 'Clippers', 'lac', '12173f', 'c8102e'], [13, 'Lakers', 'lal', '552583', 'fdb927'], [29, 'Grizzlies', 'mem', '5d76a9', '12173f'], [14, 'Heat', 'mia', '98002e', '000000'], [15, 'Bucks', 'mil', '00471b', 'eee1c6'], [16, 'Timberwolves', 'min', '266092', '79bc43'], [3, 'Pelicans', 'no', '0a2240', 'b4975a'], [18, 'Knicks', 'ny', '1d428a', 'f58426'], [25, 'Thunder', 'okc', '007ac1', 'ef3b24'], [19, 'Magic', 'orl', '0150b5', '9ca0a3'], [20, '76ers', 'phi', '1d428a', 'e01234'], [21, 'Suns', 'phx', '29127a', 'e56020'], [22, 'Trail Blazers', 'por', 'e03a3e', '000000'], [23, 'Kings', 'sac', '5a2d81', '6a7a82'], [24, 'Spurs', 'sa', '000000', 'c4ced4'], [28, 'Raptors', 'tor', 'd91244', '000000'], [26, 'Jazz', 'utah', '4e008e', '79a3dc'], [27, 'Wizards', 'wsh', 'e31837', '002b5c']]
};

var football = [], nba = [], footNow = [], footDays = [];
var myTeams = readList('myteams');   // [{ k: 'f819', id, name, logo, c, ca }]

/** Imagem da ESPN já no tamanho certo (as originais têm 500 px ou mais). */
function esp(url, w, h) {
  if (!url) return '';
  var m = /^https?:\/\/a\.espncdn\.com(\/i\/[^?]+)$/.exec(url);
  return m ? 'https://a.espncdn.com/combiner/i?img=' + m[1] + '&w=' + w + '&h=' + (h || w) + '&transparent=true' : url;
}
function teamLogo(sport, id, ab) {
  return 'https://a.espncdn.com/i/teamlogos/' + (sport === 'n' ? 'nba/500-dark/' + ab : 'soccer/500/' + id) + '.png';
}
function isMine(team) { return !!team && myTeams.some(function (x) { return x.k === team.k; }); }
function mine(m) { return isMine(m.home) || isMine(m.away); }
function toggleTeam(team) {
  var had = isMine(team);
  if (had) myTeams = myTeams.filter(function (x) { return x.k !== team.k; });
  else myTeams.push({ k: team.k, id: team.id, name: team.name, logo: team.logo, c: team.c, ca: team.ca });
  try { localStorage.setItem('myteams', JSON.stringify(myTeams)); } catch (e) { }
  sortMatches(football); sortMatches(nba);
  renderSports();
  if (!had && team.k.charAt(0) === 'f') loadNextGames();
  return !had;
}

function rank(m) { return m.state === 'in' ? 0 : m.state === 'pre' ? 1 : 2; }
/** Ordem: jogo do seu time (até 2 dias), ao vivo, próximo jogo distante do seu time, depois os outros. */
function place3(m) {
  if (mine(m)) return m.time < Date.now() + 48 * 3600000 ? rank(m) : 4;
  return m.state === 'in' ? 3 : m.state === 'pre' ? 5 : 6;
}
function sortMatches(a) {
  a.sort(function (x, y) {
    var rx = place3(x), ry = place3(y);
    if (rx !== ry) return rx - ry;
    rx = rank(x);
    return rx === 2 ? y.time - x.time : x.time - y.time;
  });
  return a;
}

/** Um jogo da ESPN no formato enxuto que o app usa e guarda. */
function parseEvent(e, slug, league) {
  var st = e.status || (e.competitions[0] && e.competitions[0].status) || {}, type = st.type || {}, c0 = e.competitions[0];
  var isNba = slug === 'nba', p = isNba ? 'n' : 'f';
  var m = { id: e.id, slug: slug, nba: isNba, league: league, time: Date.parse(e.date), tv: e.timeValid !== false && c0.timeValid !== false,
    state: type.state, st: type.name || '', clock: st.displayClock || '', period: st.period || 0,
    venue: c0.venue ? c0.venue.fullName : '', venueId: c0.venue ? c0.venue.id : '' };
  c0.competitors.forEach(function (t) {
    var tm = t.team, side = t.homeAway === 'home' ? 'home' : 'away';
    var logo = tm.logoDark || tm.logo || (tm.logos && tm.logos[0] && tm.logos[0].href) || '';
    var o = { k: p + tm.id, id: tm.id, name: tm.shortDisplayName || tm.displayName, logo: logo.replace('/scoreboard/', '/'), c: tm.color || '', ca: tm.alternateColor || '',
      s: t.score && t.score.displayValue != null ? t.score.displayValue : t.score, rec: t.records && t.records[0] ? t.records[0].summary : '', form: t.form || '' };
    var L = (t.leaders || []).filter(function (l) { return l.name === 'points' || l.name === 'pointsPerGame'; })[0];
    var top = L && L.leaders && L.leaders[0];
    if (top && top.athlete) o.star = { n: top.athlete.shortName || top.athlete.displayName, v: top.displayValue, h: top.athlete.headshot || '' };
    m[side] = o;
  });
  return m.home && m.away ? m : null;
}
function parseBoard(b, slug) {
  var league = slug === 'nba' ? 'NBA' : (b.leagues && b.leagues[0] ? b.leagues[0].name : '');
  return (b.events || []).map(function (e) { try { return parseEvent(e, slug, league); } catch (x) { return null; } }).filter(Boolean);
}
/** Junta listas sem repetir jogo (a primeira lista manda) e corta o que está fora da janela de horas. */
function mergeMatches(lists, back, ahead) {
  var seen = {}, out = [], now = Date.now();
  lists.forEach(function (l) {
    (l || []).forEach(function (m) {
      if (seen[m.id]) return;
      seen[m.id] = 1;
      if (m.state !== 'in' && (m.time < now - back * 3600000 || (m.time > now + ahead * 3600000 && !m.next))) return;
      out.push(m);
    });
  });
  return sortMatches(out);
}

function footSlugs() {
  var s = LEAGUES.slice();
  // campeonato de um time seu que joga nos próximos dias e não está na lista (ex.: estaduais)
  Object.keys(nextGames).forEach(function (k) {
    var m = nextGames[k] && nextGames[k].m;
    if (m && isMine({ k: k }) && m.time < Date.now() + 8 * 86400000 && s.indexOf(m.slug) < 0) s.push(m.slug);
  });
  return s;
}
var calendars = {};
/** Placar de agora: rápido, uma chamada por campeonato. */
function loadFootball() {
  return Promise.all(footSlugs().map(function (l) {
    return getJSON(ESPN + 'soccer/' + l + '/scoreboard?lang=pt&region=br').then(function (b) {
      var g = b.leagues && b.leagues[0];
      calendars[l] = g && g.calendarType === 'day' ? (g.calendar || []).map(function (d) { return String(d).substr(0, 10).replace(/-/g, ''); }) : null;
      return parseBoard(b, l);
    }).catch(function () { return null; });
  })).then(function (r) {
    if (r.every(function (x) { return !x; })) return;   // sem internet: fica o que já estava
    footNow = [].concat.apply([], r.filter(Boolean));
    store('footNow', footNow);
    setFootball();
    if (due('footDays', 3 * 3600000)) loadFootDays();
  });
}
/** Próximos 7 dias. A ESPN só aceita um dia por vez; nos campeonatos com calendário, pede só os dias com jogo. */
function loadFootDays() {
  var jobs = [], out = [], failed = 0;
  var days = [];
  for (var i = 0; i < 8; i++) { var d = new Date(Date.now() - 5 * 3600000 + i * 86400000); days.push(d.getUTCFullYear() + pad(d.getUTCMonth() + 1) + pad(d.getUTCDate())); }
  footSlugs().forEach(function (l) {
    days.forEach(function (d) { if (!calendars[l] || calendars[l].indexOf(d) >= 0) jobs.push([l, d]); });
  });
  function next() {
    var j = jobs.shift();
    if (!j) return Promise.resolve();
    return getJSON(ESPN + 'soccer/' + j[0] + '/scoreboard?lang=pt&region=br&dates=' + j[1])
      .then(function (b) { out = out.concat(parseBoard(b, j[0])); }).catch(function () { failed++; }).then(next);
  }
  var total = jobs.length;
  return Promise.all([next(), next(), next()]).then(function () {
    if (!total || failed === total) { last.footDays = 0; return; }
    footDays = out;
    store('footDays', footDays);
    setFootball();
  });
}

/** Próximo jogo de cada time que a pessoa segue, mesmo que falte mais de uma semana. */
var nextGames = {};
(function () { var c = cached('nextGames'); if (c) nextGames = c.v || {}; })();
function loadNextGames() {
  var todo = myTeams.filter(function (t) {
    var n = nextGames[t.k];
    return t.k.charAt(0) === 'f' && (!n || Date.now() - n.t > 12 * 3600000 || (n.m && n.m.time < Date.now() - 3 * 3600000));
  });
  return todo.reduce(function (p, t) {
    return p.then(function () {
      return getText(ESPN + 'soccer/all/teams/' + t.id + '/schedule?fixture=true&lang=pt&region=br').then(function (s) {
        var ev = (JSON.parse(s).events || []).filter(function (e) { return Date.parse(e.date) > Date.now() - 2 * 3600000; })
          .sort(function (a, b) { return Date.parse(a.date) - Date.parse(b.date); })[0];
        var m = ev ? parseEvent(ev, ev.league.slug, ev.league.name) : null;
        if (m) {
          m.next = true;
          ['home', 'away'].forEach(function (s) { if (m[s].k === t.k) { m[s].c = t.c; m[s].ca = t.ca; } m[s].s = ''; });
        }
        nextGames[t.k] = { t: Date.now(), m: m };
      }).catch(function (e) { console.log('agenda', t.name, e); });
    });
  }, Promise.resolve()).then(function () {
    if (!todo.length) return;
    store('nextGames', nextGames);
    setFootball();
  });
}

function setFootball() {
  var next = myTeams.map(function (t) { return nextGames[t.k] && nextGames[t.k].m; }).filter(Boolean);
  football = mergeMatches([footNow, footDays, next], 6, 168).slice(0, 30);
  watchMine(football);
  renderSports();
}

function usDate(ms) {   // data no horário de Nova York (a "rodada" da NBA)
  var d = new Date(ms - 5 * 3600000);
  return d.getUTCFullYear() + pad(d.getUTCMonth() + 1) + pad(d.getUTCDate());
}
function loadNba() {
  var base = ESPN + 'basketball/nba/scoreboard?lang=pt&region=br';
  return Promise.all([getJSON(base), getJSON(base + '&dates=' + usDate(Date.now() + 86400000)).catch(function () { return {}; })])
    .then(function (b) {
      nba = mergeMatches([parseBoard(b[0], 'nba'), parseBoard(b[1], 'nba')], 14, 48);
      store('nba2', nba);
      watchMine(nba);
      renderSports();
    }).catch(function (e) { console.log('nba', e); });
}

function anyLive(list) {
  var now = Date.now();
  return list.some(function (m) { return m.state === 'in' || (m.state === 'pre' && m.time - now < 20 * 60000 && m.time > now - 3 * 3600000); });
}

function when(m) {
  var d = new Date(m.time), n = new Date(), t = pad(d.getHours()) + ':' + pad(d.getMinutes());
  var days = Math.round((new Date(d.getFullYear(), d.getMonth(), d.getDate()) - new Date(n.getFullYear(), n.getMonth(), n.getDate())) / 86400000);
  var date = DOW[d.getDay()] + ' ' + pad(d.getDate()) + '/' + pad(d.getMonth() + 1);
  if (m.tv === false) return date + ', a definir';
  if (days === 0) return 'Hoje ' + t;
  if (days === 1) return t === '00:00' ? 'Hoje à meia-noite' : d.getHours() < 5 ? 'Madrugada ' + t : 'Amanhã ' + t;
  return (days < 7 ? DOW[d.getDay()] : date) + ' ' + t;
}
/** "3º quarto 4:32", "Intervalo", "67'", "Encerrado", "Sáb 09:30"... */
function gameStatus(m) {
  if (m.state === 'pre') return when(m);
  if (m.state === 'post') return /POSTPONED|CANCEL/.test(m.st) ? 'Adiado' : 'Encerrado';
  if (/HALFTIME/.test(m.st)) return 'Intervalo';
  if (!m.nba) return /SHOOTOUT/.test(m.st) ? 'Pênaltis' : m.clock;
  var q = m.period > 4 ? 'Prorrogação' : m.period + 'º quarto';
  return /END_PERIOD/.test(m.st) ? 'Fim do ' + q : q + ' ' + m.clock;
}

/* ---------------- cores dos times */
function rgb(h) { h = String(h || '').replace('#', ''); if (h.length !== 6) h = '26324a'; return [parseInt(h.substr(0, 2), 16), parseInt(h.substr(2, 2), 16), parseInt(h.substr(4, 2), 16)]; }
function light(c) { return (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255; }
function dim(c, k) { return c.map(function (v) { return Math.round(v * k); }); }
function css(c, a) { return a == null ? 'rgb(' + c.join(',') + ')' : 'rgba(' + c.join(',') + ',' + a + ')'; }
/** Cor do time em que letra branca continua legível. */
function solid(c, ca) {
  var a = rgb(c), b = rgb(ca);
  if (light(a) > 0.5 && light(b) <= 0.5 && light(b) > 0.04) a = b;
  var top = Math.max(a[0], a[1], a[2]);
  if (top > 205 && light(a) <= 0.5) a = dim(a, 205 / top);   // vermelho e azul puros cansam a vista na TV
  if (top > 170 && Math.min(a[0], a[1], a[2]) < 30) a = [a[0] * 0.8 + 14, a[1] * 0.8 + 18, a[2] * 0.8 + 24].map(Math.round);
  return light(a) > 0.5 ? dim(a, 0.5 / light(a)) : light(a) < 0.07 ? a.map(function (v) { return v + 26; }) : a;
}
function gap(a, b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); }
function pairColors(h, a) {
  var x = solid(h.c, h.ca), y = solid(a.c, a.ca);
  if (gap(x, y) < 90) { var z = solid(a.ca, a.c); y = gap(x, z) >= 90 ? z : dim(y, 0.45); }
  return [x, y];
}
/** Lado esquerdo e direito do placar: NBA mostra o visitante primeiro; futebol, o mandante. */
function sides(m) {
  var c = pairColors(m.home, m.away);
  return m.nba ? { a: m.away, b: m.home, ca: c[1], cb: c[0] } : { a: m.home, b: m.away, ca: c[0], cb: c[1] };
}
/* Escudo reserva: as iniciais do time, quando a ESPN não tem o escudo. */
function initials(name) {
  var p = String(name || '?').split(/[\s-]+/).filter(function (x) { return x.length > 2; }), s = (p.length > 1 ? p[0][0] + p[p.length - 1][0] : String(name).slice(0, 2)).toUpperCase();
  return 'data:image/svg+xml,' + encodeURIComponent('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="200" height="200"><circle cx="50" cy="50" r="46" fill="#fff" fill-opacity=".16" stroke="#fff" stroke-opacity=".5" stroke-width="3"/><text x="50" y="64" font-family="sans-serif" font-weight="bold" font-size="40" fill="#fff" text-anchor="middle">' + s.replace(/[&<>]/g, '') + '</text></svg>');
}
function logoImg(team, size, cls) {
  var i = new Image();
  i.className = cls || 'lg';
  i.alt = '';
  var none = function () { i.onerror = null; i.src = initials(team.name); };
  i.onerror = none;
  if (team.logo) i.src = esp(team.logo, size); else none();
  return i;
}

/* ---------------- avisos dos times seguidos (só com o Lisinho na tela) */
var seenGames = {}, warned = {};
function watchMine(list) {
  list.forEach(function (m) {
    var old = seenGames[m.id];
    seenGames[m.id] = { state: m.state, h: +m.home.s || 0, a: +m.away.s || 0 };
    if (!old || !mine(m) || !on('alerts')) return;
    var n = seenGames[m.id];
    if (old.state === 'pre' && m.state === 'in') notice(m, 'Começou o jogo');
    else if (m.state === 'in' && !m.nba && (n.h > old.h || n.a > old.a)) notice(m, 'Gol do ' + (n.h > old.h ? m.home : m.away).name);
    else if (old.state === 'in' && m.state === 'post') notice(m, 'Fim de jogo');
  });
}
function warnSoon() {
  if (!on('alerts')) return;
  football.concat(nba).forEach(function (m) {
    var left = m.time - Date.now();
    if (m.state !== 'pre' || m.tv === false || !mine(m) || warned[m.id] || left > 10 * 60000 || left < 0) return;
    warned[m.id] = 1;
    notice(m, 'Começa em ' + Math.max(1, Math.round(left / 60000)) + ' min');
  });
}
var noticeTimer;
function notice(m, text) {
  if (document.hidden) return;
  var s = sides(m), n = $('notice');
  n.innerHTML = '';
  add(n, logoImg(s.a, 120), add(el('div'), el('b', null, text), el('div', null, m.state === 'pre' ? s.a.name + ' x ' + s.b.name : s.a.name + ' ' + (s.a.s || 0) + ' x ' + (s.b.s || 0) + ' ' + s.b.name)), logoImg(s.b, 120));
  n.classList.remove('hidden');
  clearTimeout(noticeTimer);
  noticeTimer = setTimeout(function () { n.classList.add('hidden'); }, 9000);
}

/* ---------------- card do jogo */
function gameCard(m, tall) {
  var s = sides(m), c = focusable(el('div', 'gm' + (m.nba ? '' : ' ft') + (tall ? ' tall' : '')), function () { openGame(m); });
  c.dataset.k = 'g:' + m.id;
  c._info = { kind: 'game', d: m };
  var ha = el('div', 'hf a'), hb = el('div', 'hf b');
  ha.style.background = 'linear-gradient(110deg,' + css(s.ca) + ',' + css(dim(s.ca, 0.55)) + ')';
  hb.style.background = 'linear-gradient(250deg,' + css(s.cb) + ',' + css(dim(s.cb, 0.55)) + ')';
  add(c, ha, hb);
  if (m.nba) { add(ha, logoImg(s.a, 200, 'wm')); add(hb, logoImg(s.b, 200, 'wm')); }
  var started = m.state !== 'pre';
  if (m.nba && s.a.star && s.b.star) {
    [[s.a, 'hd l'], [s.b, 'hd r']].forEach(function (x) { if (x[0].star.h) { var i = new Image(); i.className = x[1]; i.src = esp(x[0].star.h, 260, 190); i.onerror = function () { i.remove(); }; add(c, i); } });
  }
  add(c, el('span', 'st' + (m.state === 'in' ? ' live' : ''), gameStatus(m)));
  if (started) {
    var hw = +s.a.s, aw = +s.b.s, post = m.state === 'post';
    add(c, el('div', 'sc l' + (post && hw < aw ? ' lose' : ''), s.a.s || '0'), el('div', 'sc r' + (post && aw < hw ? ' lose' : ''), s.b.s || '0'));
  }
  if (!m.nba || !started) add(c, logoImg(s.a, 200, 'lg l'), logoImg(s.b, 200, 'lg r'));
  var f = el('div', 'gf');
  [s.a, s.b].forEach(function (t) {
    var b = el('div'), n = el('div', 'nm');
    if (isMine(t)) add(n, ic('star', 20));
    add(n, document.createTextNode(t.name));
    add(b, n);
    if (m.nba && t.star) add(b, el('div', 'mu', t.star.n + ' ' + t.star.v));
    add(f, b);
  });
  if (tall && !m.nba) add(c, el('div', 'lgn', m.league));
  return add(c, f);
}

/* ---------------- ficha do jogo */
var STAT_NBA = [['fieldGoalPct', 'Arremessos', '%'], ['threePointFieldGoalPct', 'Bolas de 3', '%'], ['totalRebounds', 'Rebotes', ''], ['assists', 'Assistências', ''], ['turnovers', 'Erros', '']];
var STAT_FOOT = [['possessionPct', 'Posse de bola', '%'], ['totalShots', 'Finalizações', ''], ['shotsOnTarget', 'No gol', ''], ['wonCorners', 'Escanteios', ''], ['foulsCommitted', 'Faltas', '']];

function openGame(m) {
  var o = openOverlay('game'), timer = null, body = el('div', 'gmBody'), head = el('div', 'gmHead'), s = sides(m);
  var bd = el('div', 'gmBg'), tint = el('div', 'gmTint');
  tint.style.background = 'linear-gradient(90deg,' + css(s.ca, 0.92) + ' 0%,' + css(s.ca, 0.35) + ' 32%,' + css(s.cb, 0.35) + ' 68%,' + css(s.cb, 0.92) + ' 100%)';
  var btns = el('div', 'btns');
  [s.a, s.b].forEach(function (t) {
    function paint(b) { var f = isMine(t); b.innerHTML = ''; add(b, ic(f ? 'check' : 'star', 28), el('span', null, (f ? 'Seguindo o ' : 'Seguir o ') + t.name)); }
    var b = button('star', '', function () { toast(toggleTeam(t) ? 'Você segue o ' + t.name + '. Os jogos dele aparecem primeiro e o Lisinho avisa quando começarem.' : 'Você deixou de seguir o ' + t.name + '.', 6000); paint(b); });
    paint(b);
    add(btns, b);
  });
  add(btns, button('back', 'Voltar', closeOverlay));
  add(o.el, bd, tint, el('div', 'gmShade'), head, body, btns);

  function paintHead() {
    head.innerHTML = '';
    var st = add(el('div', 'gmSt'), el('span', 'pill' + (m.state === 'in' ? ' live' : ''), (m.state === 'in' && !/HALF/.test(m.st) ? 'Ao vivo, ' : '') + gameStatus(m)), el('div', null, [m.league, m.venue].filter(Boolean).join(', ')));
    function side(t, right) {
      var d = el('div', 'gmTeam' + (right ? ' r' : '')), n = add(el('div'), el('h2', null, t.name), el('p', null, record(t, m)));
      return right ? add(d, n, logoImg(t, 250)) : add(d, logoImg(t, 250), n);
    }
    var mid = el('div', 'gmScore');
    if (m.state === 'pre') add(mid, el('span', 'x', 'x'));
    else {
      var a = +s.a.s || 0, b = +s.b.s || 0;
      add(mid, el('span', a < b ? 'lose' : '', String(a)), el('span', b < a ? 'lose' : '', String(b)));
    }
    add(head, st, add(el('div', 'gmRow'), side(s.a, false), mid, side(s.b, true)));
  }
  paintHead();
  add(body, el('p', 'mu gmWait', 'Buscando os detalhes do jogo…'));

  function load() {
    var url = ESPN + (m.nba ? 'basketball/nba' : 'soccer/' + m.slug) + '/summary?lang=pt&region=br&event=' + m.id;
    getText(url).then(function (t) {
      if (o.closed) return;
      var j = JSON.parse(t), c = j.header && j.header.competitions && j.header.competitions[0];
      if (c && c.status) {
        m.state = c.status.type.state; m.st = c.status.type.name || ''; m.period = c.status.period || m.period; m.clock = c.status.displayClock || m.clock;
        c.competitors.forEach(function (x) { var t = m[x.homeAway]; if (t && x.score != null) t.s = x.score; if (t && x.team && x.team.form) t.form = x.team.form; });
      }
      var v = j.gameInfo && j.gameInfo.venue;
      if (v && v.fullName) m.venue = v.fullName;
      var pic = v && v.images && v.images[0] && v.images[0].href;
      if (pic && !bd.style.backgroundImage) bd.style.backgroundImage = 'url(' + esp(pic, 1280, 720).replace('&transparent=true', '') + ')';
      paintHead();
      body.innerHTML = '';
      gameBody(body, m, s, j, c);
      if (!body.firstChild) add(body, el('p', 'mu gmWait', 'A ESPN ainda não publicou detalhes deste jogo.'));
    }).catch(function () {
      if (!o.closed && body.querySelector('.gmWait')) { body.innerHTML = ''; add(body, el('p', 'mu gmWait', 'Não deu para buscar os detalhes agora.')); }
    });
  }
  load();
  timer = setInterval(function () { if (m.state === 'in' || Math.abs(m.time - Date.now()) < 15 * 60000) load(); }, 30000);
  o.onClose = function () { clearInterval(timer); };
  o.start();
}
function record(t, m) {
  if (!t.rec) return '';
  var p = t.rec.split('-');
  if (m.nba) return p[0] + ' vitórias, ' + p[1] + ' derrotas';
  return p.length === 3 ? p[0] + ' V, ' + p[1] + ' E, ' + p[2] + ' D' : t.rec;
}
function box(title, cls) { return add(el('div', 'gmBox' + (cls ? ' ' + cls : '')), el('h3', null, title)); }
function find(list, f) { return (list || []).filter(f)[0]; }

function gameBody(body, m, s, j, c) {
  var left = el('div', 'gmCol'), right = el('div', 'gmCol');
  function comp(t) { return c && find(c.competitors, function (x) { return String(x.team.id) === String(t.id); }); }
  function stats(t) { return j.boxscore && find(j.boxscore.teams, function (x) { return String(x.team.id) === String(t.id); }); }
  if (m.nba && m.state !== 'pre') {
    var la = comp(s.a), lb = comp(s.b), n = Math.max(4, (la && la.linescores || []).length);
    var tb = el('table'), hr = el('tr');
    add(hr, el('td'));
    for (var i = 1; i <= n; i++) add(hr, el('td', null, i > 4 ? 'P' + (i - 4) : i + 'º'));
    add(hr, el('td', null, 'Total'));
    add(tb, hr);
    [[s.a, la], [s.b, lb]].forEach(function (x) {
      var r = el('tr');
      add(r, el('td', null, x[0].name));
      for (var i = 0; i < n; i++) { var q = x[1] && x[1].linescores && x[1].linescores[i]; add(r, el('td', null, q ? q.displayValue : '')); }
      add(tb, add(r, el('td', 'tot', x[0].s || '0')));
    });
    add(left, add(box('Placar por quarto'), tb));
  }
  if (!m.nba && m.state !== 'pre') {
    var ev = (j.keyEvents || []).filter(function (k) { return k.scoringPlay || /red-card|penalty---missed/.test(k.type && k.type.type || ''); });
    var b = box('Gols e expulsões');
    if (!ev.length) add(b, el('p', 'mu', 'Nenhum gol até agora.'));
    ev.slice(-6).forEach(function (k) {
      var who = k.participants && k.participants[0] && k.participants[0].athlete.displayName, tm = k.team && (String(k.team.id) === String(s.a.id) ? s.a : s.b);
      var card = /red-card/.test(k.type.type);
      add(b, add(el('div', 'gmEv'), el('b', null, k.clock && k.clock.displayValue || ''), tm && logoImg(tm, 80), el('i', card ? 'red' : 'gol'),
        el('span', null, (who || k.type.text) + (card ? ', expulso' : /own/.test(k.type.type) ? ', contra' : /penalty/.test(k.type.type) ? (k.scoringPlay ? ', de pênalti' : ', perdeu o pênalti') : ''))));
    });
    add(left, b);
  }
  var wp = j.winprobability && j.winprobability[j.winprobability.length - 1];
  if (m.nba && wp && m.state === 'in') {
    var home = Math.round(wp.homeWinPercentage * 100), pb = clamp(home, 1, 99), pa = 100 - pb;   // na NBA o mandante fica à direita
    add(right, add(box('Chance de vitória'), bar(pa, pb, s), add(el('div', 'gmPair'), el('span', null, s.a.name + ' ' + pa + '%'), el('span', null, s.b.name + ' ' + pb + '%'))));
  }
  var sa = stats(s.a), sb = stats(s.b);
  if (m.state !== 'pre' && sa && sb && sa.statistics.length) {
    var st = box(m.nba ? 'Comparação' : 'Números do jogo');
    (m.nba ? STAT_NBA.slice(0, wp && m.state === 'in' ? 3 : 5) : STAT_FOOT).forEach(function (d) {
      var x = find(sa.statistics, function (q) { return q.name === d[0]; }), y = find(sb.statistics, function (q) { return q.name === d[0]; });
      if (!x || !y) return;
      var va = Math.round(parseFloat(x.displayValue)) || 0, vb = Math.round(parseFloat(y.displayValue)) || 0;
      add(st, add(el('div', 'gmStat'), el('b', null, va + d[2]), add(el('div'), el('span', null, d[1]), bar(va, vb, s)), el('b', null, vb + d[2])));
    });
    add(right, st);
  }
  if (!m.nba && m.state === 'pre') {
    var fm = box('Últimos jogos');
    [s.a, s.b].forEach(function (t) {
      if (!t.form) return;
      var r = el('span', 'form');
      t.form.split('').forEach(function (x) { add(r, el('i', 'f' + x, x)); });
      add(fm, add(el('div', 'gmForm'), logoImg(t, 80), el('span', 'nm', t.name), r));
    });
    if (fm.children.length > 1) add(left, fm);
  }
  if (left.firstChild || right.firstChild) add(body, add(el('div', 'gmCols'), left, right));
  if (m.nba) {
    var ppl = [], NAMES = { points: 'Pontos', rebounds: 'Rebotes', assists: 'Assistências', pointsPerGame: 'Pontos por jogo', reboundsPerGame: 'Rebotes por jogo', assistsPerGame: 'Assist. por jogo' };
    [s.a, s.b].forEach(function (t) {
      var L = find(j.leaders, function (x) { return String(x.team.id) === String(t.id); });
      ((L && L.leaders) || []).forEach(function (l) { var p = l.leaders && l.leaders[0]; if (p && NAMES[l.name]) ppl.push({ t: t, l: NAMES[l.name], p: p, o: /^points/.test(l.name) ? 0 : /^reb/.test(l.name) ? 1 : 2 }); });
    });
    ppl.sort(function (a, b) { return a.o - b.o; });
    if (ppl.length) {
      var row = el('div', 'gmPpl');
      ppl.slice(0, 4).forEach(function (x) {
        var i = new Image(), h = x.p.athlete.headshot;
        i.src = esp(h && (h.href || h), 260, 190);
        i.onerror = function () { i.style.visibility = 'hidden'; };
        add(row, add(el('div'), i, add(el('div'), el('span', 'mu', x.l), el('b', null, x.p.athlete.shortName || x.p.athlete.displayName)), el('strong', null, x.p.displayValue)));
      });
      add(body, add(box(m.state === 'pre' ? 'Destaques da temporada' : 'Destaques do jogo', 'wide'), row));
    }
  }
}
function bar(a, b, s) {
  var d = el('div', 'bar'), x = el('i'), y = el('i'), t = a + b || 1;
  x.style.width = (a + b ? a / t * 100 : 50) + '%'; x.style.background = css(bright(s.ca)); y.style.background = css(bright(s.cb));
  return add(d, x, y);
}
/** Clareia uma cor escura de time para virar barra em fundo escuro. */
function bright(c) { var l = light(c); return l < 0.4 ? c.map(function (v) { return Math.round(v + (255 - v) * (0.4 - l)); }) : c; }

/* ================================================================ notícias (g1) */

var SECTIONS = [['', 'Principais'], ['brasil/', 'Brasil'], ['economia/', 'Economia'], ['politica/', 'Política'], ['tecnologia/', 'Tecnologia'],
  ['pop-arte/', 'Pop e arte'], ['mundo/', 'Mundo'], ['ciencia/', 'Ciência'], ['saude/', 'Saúde']];
var UF = { ac: 'Acre', al: 'Alagoas', ap: 'Amapá', am: 'Amazonas', ba: 'Bahia', ce: 'Ceará', df: 'Distrito Federal', es: 'Espírito Santo', go: 'Goiás',
  ma: 'Maranhão', mt: 'Mato Grosso', ms: 'Mato Grosso do Sul', mg: 'Minas Gerais', pa: 'Pará', pb: 'Paraíba', pr: 'Paraná', pe: 'Pernambuco', pi: 'Piauí',
  rj: 'Rio de Janeiro', rn: 'Rio Grande do Norte', rs: 'Rio Grande do Sul', ro: 'Rondônia', rr: 'Roraima', sc: 'Santa Catarina', sp: 'São Paulo', se: 'Sergipe', to: 'Tocantins' };
var news = [];

/** Resultado de loteria, listas de vídeos e resumos de telejornal não entram. */
function boringNews(t) {
  if (/^(v[ií]deos?\b|resum[aã]o|assista|ao vivo)/i.test(t)) return true;
  return /(mega[- ]sena|quina|lotof[aá]cil|lotomania|dupla sena|timemania|dia de sorte|super sete|milion[aá]ria|loteca|loterias?)/i.test(t)
    && /(resultado|concurso|n[uú]meros sorteados)/i.test(t);
}
function newsPlace(link) {
  var p = link.replace(/^https?:\/\/[^/]+\//, '').split('/')[0];
  if (UF[p]) return UF[p];
  var s = find(SECTIONS, function (x) { return x[0] && x[0] === p + '/'; });
  return s ? s[1] : p.split('-').map(function (w) { return w.length > 2 ? cap(w) : w; }).join(' ');
}
function parseNews(xml) {
  var items = new DOMParser().parseFromString(xml, 'text/xml').getElementsByTagName('item'), out = [];
  function tx(e, n) { var t = e.getElementsByTagName(n)[0]; return t ? t.textContent.trim() : ''; }
  for (var i = 0; i < items.length && out.length < 14; i++) {
    var e = items[i], t = tx(e, 'title').replace(/\s*;?\s*V[IÍ]DEO$/i, ''), link = tx(e, 'link');
    if (!t || !link || boringNews(t)) continue;
    var m = e.getElementsByTagName('media:content')[0], d = Date.parse(tx(e, 'pubDate'));
    out.push({ t: t, s: tx(e, 'atom:subtitle').replace(/^[a-z0-9]+(-[a-z0-9]+){3,}\s+/, ''), link: link, img: m ? m.getAttribute('url') : '', d: d || 0, p: newsPlace(link) });
  }
  // com foto primeiro: é o que dá cara para a fileira
  return out.filter(function (n) { return n.img; }).concat(out.filter(function (n) { return !n.img; }));
}
function loadNews() {
  if (!on('news')) { renderNews(); return; }
  return getText('https://g1.globo.com/rss/g1/' + pref('newsSec', '')).then(function (xml) {
    var n = parseNews(xml);
    if (!n.length) return;
    news = n; store('news2', n); renderNews(); renderNow();
  }).catch(function (e) { console.log('g1', e); });
}
function ago(ms) {
  if (!ms) return '';
  var m = Math.round((Date.now() - ms) / 60000);
  return m < 2 ? 'agora' : m < 60 ? 'há ' + m + ' min' : m < 1440 ? 'há ' + Math.round(m / 60) + 'h' : 'há ' + Math.round(m / 1440) + (m < 2160 ? ' dia' : ' dias');
}

/* As fotos do g1 vêm em até 4K (uns 30 MB cada na memória) e a TV tem 1 GB. Aqui cada uma é baixada
 * sozinha, reduzida para 960x540 em um canvas, e a original é descartada. */
var photos = {}, photoOrder = [], photoQueue = [], photoBusy = false;
function photo(url, cb) {
  if (!url) return;
  if (photos[url]) return cb(photos[url]);
  photoQueue.push([url, cb]);
  nextPhoto();
}
function nextPhoto() {
  if (photoBusy || !photoQueue.length) return;
  var j = photoQueue.shift();
  if (photos[j[0]]) { j[1](photos[j[0]]); return nextPhoto(); }
  photoBusy = true;
  var i = new Image();
  function end() { i.onload = i.onerror = null; i.src = ''; photoBusy = false; setTimeout(nextPhoto, 30); }
  i.onload = function () {
    var c = document.createElement('canvas');
    c.width = 960; c.height = 540;
    cover(c, i, i.naturalWidth, i.naturalHeight);
    photos[j[0]] = c;
    photoOrder.push(j[0]);
    if (photoOrder.length > 18) delete photos[photoOrder.shift()];
    j[1](c);
    end();
  };
  i.onerror = end;
  i.src = j[0];
}
function cover(c, src, w, h) {
  var k = Math.max(c.width / w, c.height / h), dw = w * k, dh = h * k;
  c.getContext('2d').drawImage(src, (c.width - dw) / 2, (c.height - dh) * 0.3, dw, dh);
}
/** Quadro de foto w x h; aparece quando a imagem fica pronta. */
function photoBox(url, w, h) {
  var b = el('div', 'ph');
  b.style.width = w + 'px'; b.style.height = h + 'px';
  if (!url) { add(b, el('span', 'g1', 'g1')); return b; }
  photo(url, function (src) {
    var c = document.createElement('canvas');
    c.width = w; c.height = h;
    cover(c, src, src.width, src.height);
    add(b, c);
  });
  return b;
}

function newsCard(n) {
  var c = focusable(el('div', 'nw'), function () { openNews(news.indexOf(n)); });
  c.dataset.k = 'w:' + n.link;
  c._info = { kind: 'news', d: n };
  return add(c, photoBox(n.img, 416, 234), el('div', 'mu', [n.p, ago(n.d)].filter(Boolean).join(', ')), el('p', null, n.t));
}
function newsTile(n) {   // versão com o texto em cima da foto, para a fileira "Agora"
  var c = focusable(el('div', 'nt'), function () { openNews(news.indexOf(n)); });
  c.dataset.k = 'w:' + n.link;
  c._info = { kind: 'news', d: n };
  return add(c, photoBox(n.img, 468, 286), add(el('div', 'ntx'), el('div', null, n.p), el('p', null, n.t)));
}

function openNews(i) {
  var o = openOverlay('news'), pic = el('div', 'nwPic'), tx = el('div', 'nwTx'), qr = el('div', 'nwQr');
  function show(d) {
    i = (i + d + news.length) % news.length;
    var n = news[i];
    pic.innerHTML = ''; tx.innerHTML = ''; qr.innerHTML = '';
    add(pic, photoBox(n.img, 960, 540));
    add(tx, add(el('div', 'nwBy'), el('span', 'g1', 'g1'), el('span', 'mu', [n.p, ago(n.d)].filter(Boolean).join(', '))), el('h1', n.t.length > 110 ? 'long' : null, n.t), el('p', null, n.s));
    add(qr, qrCanvas(n.link, 232), add(el('div'), el('b', null, 'Leia no celular'), el('p', null, 'Aponte a câmera para o código e a notícia abre inteira no g1.')));
  }
  add(o.el, pic, tx, qr, add(el('div', 'btns'), button('right', 'Próxima', function () { show(1); }), button('back', 'Voltar', closeOverlay)));
  show(0);
  o.start();
}

/* ---------------- QR code (modo byte, correção M). Segue a norma ISO/IEC 18004. */
var QR_ECC = [0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26];
var QR_BLK = [0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16];
function qrMatrix(text) {
  var bytes = unescape(encodeURIComponent(text)).split('').map(function (c) { return c.charCodeAt(0); });
  function raw(v) { var r = (16 * v + 128) * v + 64; if (v >= 2) { var n = Math.floor(v / 7) + 2; r -= (25 * n - 10) * n - 55; if (v >= 7) r -= 36; } return Math.floor(r / 8); }
  function cap8(v) { return raw(v) - QR_ECC[v] * QR_BLK[v]; }
  var ver = 1;
  while (ver <= 20 && cap8(ver) < bytes.length + (ver < 10 ? 2 : 3)) ver++;
  if (ver > 20) return null;
  // dados
  var bits = [];
  function put(v, n) { for (var i = n - 1; i >= 0; i--) bits.push((v >>> i) & 1); }
  put(4, 4); put(bytes.length, ver < 10 ? 8 : 16);
  bytes.forEach(function (b) { put(b, 8); });
  var room = cap8(ver) * 8;
  put(0, Math.min(4, room - bits.length));
  while (bits.length % 8) bits.push(0);
  var data = [];
  for (var i = 0; i < bits.length; i += 8) data.push(parseInt(bits.slice(i, i + 8).join(''), 2));
  for (var p = 0xEC; data.length < cap8(ver); p ^= 0xEC ^ 0x11) data.push(p);
  // correção de erro (Reed-Solomon)
  function mul(x, y) { var z = 0; for (var i = 7; i >= 0; i--) { z = (z << 1) ^ ((z >>> 7) * 0x11D); z ^= ((y >>> i) & 1) * x; } return z; }
  var deg = QR_ECC[ver], div = [], root = 1, k, j;
  for (i = 0; i < deg; i++) div.push(i === deg - 1 ? 1 : 0);
  for (i = 0; i < deg; i++) { for (j = 0; j < deg; j++) { div[j] = mul(div[j], root); if (j + 1 < deg) div[j] ^= div[j + 1]; } root = mul(root, 2); }
  function ecc(d) {
    var r = div.map(function () { return 0; });
    d.forEach(function (b) { var f = b ^ r.shift(); r.push(0); div.forEach(function (c, i) { r[i] ^= mul(c, f); }); });
    return r;
  }
  var nb = QR_BLK[ver], total = raw(ver), nshort = nb - total % nb, slen = Math.floor(total / nb), blocks = [];
  for (i = 0, k = 0; i < nb; i++) {
    var dat = data.slice(k, k + slen - deg + (i < nshort ? 0 : 1));
    k += dat.length;
    var e = ecc(dat);
    if (i < nshort) dat.push(0);
    blocks.push(dat.concat(e));
  }
  var all = [];
  for (i = 0; i < blocks[0].length; i++) blocks.forEach(function (b, j) { if (i !== slen - deg || j >= nshort) all.push(b[i]); });
  // desenho
  var size = ver * 4 + 17, M = [], F = [];
  for (i = 0; i < size; i++) { M.push([]); F.push([]); for (j = 0; j < size; j++) { M[i].push(0); F[i].push(0); } }
  function set(x, y, v) { M[y][x] = v ? 1 : 0; F[y][x] = 1; }
  for (i = 0; i < size; i++) { set(6, i, i % 2 === 0); set(i, 6, i % 2 === 0); }
  [[3, 3], [size - 4, 3], [3, size - 4]].forEach(function (c) {
    for (var dy = -4; dy <= 4; dy++) for (var dx = -4; dx <= 4; dx++) {
      var d = Math.max(Math.abs(dx), Math.abs(dy)), x = c[0] + dx, y = c[1] + dy;
      if (x >= 0 && x < size && y >= 0 && y < size) set(x, y, d !== 2 && d !== 4);
    }
  });
  var al = [];
  if (ver > 1) {
    var na = Math.floor(ver / 7) + 2, step = Math.ceil((size - 13) / (na * 2 - 2)) * 2;
    al = [6];
    for (var pos = size - 7; al.length < na; pos -= step) al.splice(1, 0, pos);
  }
  al.forEach(function (ax, i) {
    al.forEach(function (ay, j) {
      if ((!i && !j) || (!i && j === al.length - 1) || (i === al.length - 1 && !j)) return;
      for (var dy = -2; dy <= 2; dy++) for (var dx = -2; dx <= 2; dx++) set(ax + dx, ay + dy, Math.max(Math.abs(dx), Math.abs(dy)) !== 1);
    });
  });
  // formato: correção M (00) + máscara 0 (000)
  var rem = 0, fmt = 0x5412;
  function fb(i) { return (fmt >>> i) & 1; }
  for (i = 0; i < 6; i++) set(8, i, fb(i));
  set(8, 7, fb(6)); set(8, 8, fb(7)); set(7, 8, fb(8));
  for (i = 9; i < 15; i++) set(14 - i, 8, fb(i));
  for (i = 0; i < 8; i++) set(size - 1 - i, 8, fb(i));
  for (i = 8; i < 15; i++) set(8, size - 15 + i, fb(i));
  set(8, size - 8, 1);
  if (ver >= 7) {
    for (rem = ver, i = 0; i < 12; i++) rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
    var vb = ver << 12 | rem;
    for (i = 0; i < 18; i++) { var a = size - 11 + i % 3, b = Math.floor(i / 3); set(a, b, (vb >>> i) & 1); set(b, a, (vb >>> i) & 1); }
  }
  for (i = 0, k = size - 1; k >= 1; k -= 2) {
    if (k === 6) k = 5;
    for (var v = 0; v < size; v++) for (j = 0; j < 2; j++) {
      var x = k - j, y = ((k + 1) & 2) === 0 ? size - 1 - v : v;
      if (F[y][x]) continue;
      var bit = i < all.length * 8 ? (all[i >>> 3] >>> (7 - (i & 7))) & 1 : 0;
      i++;
      M[y][x] = bit ^ ((x + y) % 2 === 0 ? 1 : 0);
    }
  }
  return M;
}
function qrCanvas(text, px) {
  var m = qrMatrix(text), c = document.createElement('canvas');
  c.className = 'qr';
  if (!m) return c;
  var n = m.length + 8, k = Math.max(2, Math.floor(px * 2 / n));
  c.width = c.height = n * k;
  c.style.width = c.style.height = px + 'px';
  var g = c.getContext('2d');
  g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height); g.fillStyle = '#000';
  m.forEach(function (r, y) { r.forEach(function (v, x) { if (v) g.fillRect((x + 4) * k, (y + 4) * k, k, k); }); });
  return c;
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
    try { localStorage.setItem('tv_apps', s); } catch (e) { }
    renderApps();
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

/** Lista na ordem escolhida pela pessoa. all = inclui os escondidos. */
function orderedApps(all) {
  var ord = appOrder();
  function pos(a) { var i = ord.indexOf(a.id); return i < 0 ? 1000 : i; }
  return appList().filter(function (a) { return all || appShownId(a.id, a.def); })
    .map(function (a, i) { return [a, i]; })
    .sort(function (x, y) { return pos(x[0]) - pos(y[0]) || x[1] - y[1]; })
    .map(function (x) { return x[0]; });
}

/** Abre o app; tenta os IDs alternativos; se nenhum existir, esconde o bloco. */
function openApp(a, i, params) {
  i = i || 0;
  luna('luna://com.webos.applicationManager/launch', params ? { id: a.ids[i], params: params } : { id: a.ids[i] }, function (r) {
    if (r && r.returnValue) { localStorage.setItem('id_' + a.name, a.ids[i]); return; }
    if (i + 1 < a.ids.length) return openApp(a, i + 1, params);
    var err = (r && r.errorText) || '';
    if (/not|exist|found|install/i.test(err)) {
      setAppPref(a.id, 0);
      toast(a.name + ' não está instalado nesta TV e saiu da lista. Dá para voltar em Ajustes.', 6000);
      renderApps();
    } else toast('Não consegui abrir ' + a.name + (err ? ': ' + err : ''));
  });
}
/** Abre o RTV já na página do filme ou da série; quem procura na lista da pessoa é o RTV. */
function openInRtv(t) {
  closeAll();
  launch(RTV, { abrir: { q: Date.now(), tipo: t.type === 'tv' ? 'serie' : 'filme', nome: t.title, original: t.original || '', ano: t.year, tmdb: t.id, capa: t.poster } });
}
function launch(id, params) {
  openApp(find(apps, function (x) { return x.ids.indexOf(id) >= 0; }) || { ids: [id], name: id }, 0, params);
}
/** Quadrado do app: usa o primeiro ícone que a TV deixar abrir; sem ícone, o nome sobre a cor. */
function appIcon(a, cls) {
  var c = el('div', cls);
  function plain() { c.innerHTML = ''; c.classList.remove('hasIcon'); c.style.background = a.color || '#1c2433'; c.textContent = a.name; }
  var tries = (a.icons && a.icons.length ? a.icons : [a.icon]).filter(Boolean);
  if (!tries.length) { plain(); return c; }
  c.classList.add('hasIcon');
  if (a.bg) c.style.background = a.bg;   // cor de fundo que o próprio app definiu
  var img = new Image();
  img.alt = '';
  img.onerror = function () { if (tries.length) img.src = tries.shift(); else plain(); };
  img.src = tries.shift();
  return add(c, img);
}

/* ================================================================ tela principal */

/* Fileiras na ordem padrão; a pessoa muda a ordem e esconde o que não quer nos Ajustes. */
var ROWS = [['apps', 'Seus apps'], ['now', 'Agora'], ['trend', 'Top 10 da semana'], ['cine', 'Nos cinemas'], ['list', 'Minha lista'],
  ['foot', 'Futebol'], ['nba', 'NBA'], ['news', 'Notícias']];
var R = {}, zone = 'row', curRow = null, cur = null, pointer = false;

function rowOrder() {
  var ids = ROWS.map(function (r) { return r[0]; }), saved = readList('p_roworder').filter(function (x) { return ids.indexOf(x) >= 0; });
  ids.forEach(function (id, i) { if (saved.indexOf(id) < 0) saved.splice(Math.min(i, saved.length), 0, id); });
  return saved;
}
/** O interruptor antigo (Futebol, NBA...) continua valendo para quem já tinha escondido. */
function rowOn(id) {
  var old = { trend: 'movies', cine: 'movies', foot: 'football', nba: 'nba', news: 'news' }[id];
  return pref('row_' + id, old ? pref(old, '1') : '1') === '1';
}
function setRowOn(id, v) {
  setPref('row_' + id, v ? '1' : '0');
  setPref('movies', rowOn('trend') || rowOn('cine') || rowOn('list') ? '1' : '0');
  setPref('football', rowOn('foot') ? '1' : '0');
}

function focusable(e, act) { e.classList.add('f'); e._act = act; return e; }
function button(icon, label, act) { return add(focusable(el('div', 'bt'), act), icon && ic(icon, 28), el('span', null, label)); }
/** Botão "Assistir no …" com o ícone do próprio app, como os logos de "Assista em"; sem ícone, o triângulo. */
function appButton(a, label, act) {
  var b = button('play', label, act), tries = (a.icons && a.icons.length ? a.icons : [a.icon]).filter(Boolean), im = new Image();
  if (!tries.length) return b;
  im.alt = '';
  im.onload = function () { b.replaceChild(im, b.firstChild); b.classList.add('app-bt'); };
  im.onerror = function () { if (tries.length) im.src = tries.shift(); };
  im.src = tries.shift();
  return b;
}
/** "Assistir no RTV" é o botão principal do Lisinho: sempre o primeiro. Sem o RTV na TV, não aparece. */
function rtvButton(t) {
  var a = find(apps, function (x) { return x.ids.indexOf(RTV) >= 0; });
  return a && keyed(appButton(a, 'Assistir no RTV', function () { openInRtv(t); }), 'b:rtv');
}

function buildMain() {
  focusable($('weather'), openWeather);
  ROWS.concat([['opts', 'Opções']]).forEach(function (d) {
    var r = R[d[0]] = el('div', 'row r-' + d[0]);
    r._id = d[0];
    r.h = el('h2', null, d[1]);
    r.track = el('div', 'track');
    r.classList.add('hidden');
    add(r, r.h, r.track);
  });
  fill('opts', [
    keyed(button('gear', 'Ajustes', openSettings), 'o:aj'),
    keyed(button('refresh', 'Atualizar', function () { toast('Atualizando…'); refreshAll(true); }), 'o:at'),
    keyed(button('tv', 'TV ao vivo', function () { launch('com.webos.app.livetv'); }), 'o:tv')]);
  orderRows();
}
function keyed(e, k) { e.dataset.k = k; return e; }
function orderRows() {
  var box = $('rows');
  rowOrder().concat(['opts']).forEach(function (id) { box.appendChild(R[id]); });
}
function shownRows() {
  return Array.prototype.filter.call($('rows').children, function (r) { return !r.classList.contains('hidden'); });
}

/** Troca o conteúdo de uma fileira sem perder o foco nem a rolagem. */
function fill(id, items, sub) {
  var r = R[id], t = r.track, had = cur && t.contains(cur), key = had ? cur.dataset.k : null, idx = had ? Array.prototype.indexOf.call(t.children, cur) : 0;
  var mem = r.mem && r.mem.dataset.k;
  t.innerHTML = '';
  items.forEach(function (e) { t.appendChild(e); });
  r.classList.toggle('hidden', !items.length);
  var small = r.h.querySelector('small');
  if (small) small.remove();
  if (sub) add(r.h, typeof sub === 'string' ? el('small', null, sub) : sub);
  function byKey(k) { return k && find(items, function (e) { return e.dataset.k === k; }); }
  r.mem = byKey(mem) || null;
  if (had) {
    var e = byKey(key) || items[Math.min(idx, items.length - 1)];
    cur = null;
    if (e) focusItem(e, true); else goHome(true);
  } else if (!overlays.length) place(true);
}

function goHome(quiet) {
  var rows = shownRows(), r = R.apps.track.firstChild && !R.apps.classList.contains('hidden') ? R.apps : rows[0];
  if (r && r.track.firstChild) focusItem(r.track.firstChild, quiet);
}

/** Alturas fixas: no destaque a fileira fica embaixo; nas outras ela sobe e o topo mostra o item em foco. */
var Y_HERO = 622, Y_ROW = 540;
function heroMode() { return zone !== 'row' || !curRow || curRow === R.apps || curRow === R.opts; }
function place(instant) {
  var rows = shownRows(), first = zone === 'row' && curRow ? curRow : rows[0];
  if (!first) return;
  var box = $('rows'), i = rows.indexOf(first);
  box.style.transition = instant ? 'none' : '';
  box.style.transform = 'translateY(' + ((heroMode() ? Y_HERO : Y_ROW) - first.offsetTop) + 'px)';
  rows.forEach(function (r, j) { r.classList.toggle('past', j < i); r.classList.toggle('far', j > i + 2); });
  if (instant) { box.offsetHeight; box.style.transition = ''; }
}
/** Rola a fileira para o lado só o necessário. */
function slide(e) {
  var tr = e.parentNode, x = e.offsetLeft, w = e.offsetWidth, s = tr._s || 0, L = 96;
  if (x - s + w > 1920 - L) s = x + w - (1920 - L);
  if (x - s < L) s = Math.max(0, x - L);
  tr._s = s;
  tr.style.transform = 'translateX(' + (-s) + 'px)';
}

function mark(e) {
  if (cur && cur !== e) cur.classList.remove('focus');
  cur = e;
  e.classList.add('focus');
}
function focusItem(e, quiet) {
  var r = e.parentNode.parentNode;
  mark(e);
  zone = 'row'; curRow = r; r.mem = e;
  if (!pointer) { if (e._open) e._open(); slide(e); }
  if (!pointer) place(quiet);
  showInfoSoon();
}
function focusHero(which) {
  var b = $('heroBtns').querySelectorAll('.f');
  if (!b.length) return false;
  zone = 'hero';
  mark(which === 'last' ? b[b.length - 1] : b[0]);
  place();
  showInfoSoon();
  return true;
}

function mainMove(dir) {
  if (!cur || !document.body.contains(cur)) return goHome();
  var rows = shownRows(), i;
  if (zone === 'weather') {
    if (dir === 'down' || dir === 'left') { if (!focusHero()) goHome(); }
    return;
  }
  if (zone === 'hero') {
    var b = Array.prototype.slice.call($('heroBtns').querySelectorAll('.f')), k = b.indexOf(cur);
    if (dir === 'left' || dir === 'right') {
      var n = b[k + (dir === 'left' ? -1 : 1)];
      if (n) { mark(n); return; }
      stepHero(dir === 'left' ? -1 : 1);   // passou da ponta: troca o filme do destaque
      focusHero(dir === 'left' ? 'last' : 'first');
    } else if (dir === 'down') { zone = 'row'; enterRow(rows[0]); }
    else if (!$('weather').classList.contains('hidden')) { zone = 'weather'; mark($('weather')); }
    return;
  }
  if (dir === 'left' || dir === 'right') {
    var s = dir === 'left' ? cur.previousElementSibling : cur.nextElementSibling;
    if (s) focusItem(s);
    return;
  }
  i = rows.indexOf(curRow) + (dir === 'up' ? -1 : 1);
  if (i < 0) { if (!focusHero() && !$('weather').classList.contains('hidden')) { zone = 'weather'; mark($('weather')); } return; }
  if (rows[i]) enterRow(rows[i]);
}
function enterRow(r) {
  if (!r) return;
  var e = r.mem && r.track.contains(r.mem) ? r.mem : r.track.firstChild;
  if (e) focusItem(e);
}

/* ---------------- fundo: duas camadas que se revezam; a escondida solta a imagem */
var bgKey = '', bgTop = 0, bgTimer;
function setBg(key, paint, url) {
  if (key === bgKey) return;
  bgKey = key;
  function go() {
    if (bgKey !== key) return;
    var a = $('bg' + bgTop), b = $('bg' + (bgTop = 1 - bgTop));
    b.innerHTML = ''; b.style.cssText = ''; b.className = 'bg';
    paint(b);
    b.offsetHeight;
    b.classList.add('on'); a.classList.remove('on');
    clearTimeout(bgTimer);
    bgTimer = setTimeout(function () { a.innerHTML = ''; a.style.backgroundImage = ''; }, 900);
  }
  if (!url) return go();
  var i = new Image();
  i.onload = go;
  i.onerror = function () { if (bgKey === key) bgPlain(); };   // sem a imagem, não deixa o fundo do item anterior
  i.src = url;
}
function bgTitle(t) {
  var u = IMG + 'w1280' + (t.backdrop || t.poster);
  setBg('t:' + tkey(t), function (b) { b.style.backgroundImage = 'url(' + u + ')'; }, u);
}
function bgGame(m) {
  var s = sides(m);
  setBg('g:' + m.id, function (b) {
    b.style.background = 'linear-gradient(115deg,#0b0f17 34%,' + css(dim(s.ca, 0.8)) + ' 60%,' + css(dim(s.cb, 0.8)) + ' 100%)';
    add(b, logoImg(s.a, 400, 'bl l'), logoImg(s.b, 400, 'bl r'));
  });
}
function bgNews(n) {
  setBg('w:' + n.link, function (b) {
    b.style.background = 'linear-gradient(200deg,#22304a 0%,#0b0f17 60%)';
    photo(n.img, function (src) {
      if (bgKey !== 'w:' + n.link) return;
      var c = document.createElement('canvas');
      c.width = 960; c.height = 540;
      c.getContext('2d').drawImage(src, 0, 0);
      add(b, add(el('div', 'bn'), c));
    });
  });
}
function bgPlain() { setBg('plain', function (b) { b.style.background = 'linear-gradient(200deg,#1d3354 0%,#111a2b 42%,#0b0f17 78%)'; }); }

/* ---------------- topo: o que está em foco */
var infoTimer, infoKey = '';
function showInfoSoon() { clearTimeout(infoTimer); infoTimer = setTimeout(showInfo, 140); }
function showInfo() {
  var i = !heroMode() && cur && cur._info;
  $('heroBtns').classList.toggle('hidden', !!i);
  if (!i) { document.body.classList.remove('browsing'); renderHero(); return; }
  document.body.classList.add('browsing');
  var key = cur.dataset.k;
  var x = $('info');
  if (i.kind === 'title') {
    var t = i.d, f = fichas[tkey(t)] && fichas[tkey(t)].now;
    infoKey = key;
    paintTitle(x, t, f);
    bgTitle(t);
    if (!f) setTimeout(function () { if (infoKey === key && !heroMode()) ficha(t).then(function (f) { if (infoKey === key && !heroMode()) paintTitle(x, t, f); }); }, 350);
    return;
  }
  infoKey = key;
  x.innerHTML = '';
  if (i.kind === 'game') {
    var m = i.d, s = sides(m), h = el('h1', (s.a.name + s.b.name).length > (m.state === 'pre' ? 20 : 13) ? 'long' : null, m.state === 'pre' ? s.a.name + ' x ' + s.b.name : s.a.name + ' ' + (s.a.s || 0) + ' x ' + (s.b.s || 0) + ' ' + s.b.name);
    var me = add(el('div', 'meta'), el('span', m.state === 'in' ? 'pill live' : 'pill', gameStatus(m)), el('span', null, m.league), m.venue && el('span', null, m.venue));
    add(x, h, me);
    var st = [s.a.star, s.b.star].filter(Boolean).map(function (p) { return p.n + ' com ' + p.v + (m.state === 'pre' ? ' pontos por jogo' : ' pontos'); });
    if (st.length) add(x, el('p', 'ov', 'Destaques: ' + st.join(' e ') + '.'));
    bgGame(m);
  } else if (i.kind === 'news') {
    var n = i.d;
    add(x, el('h1', 'head' + (n.t.length > 90 ? ' xlong' : ''), n.t), add(el('div', 'meta'), el('span', 'g1', 'g1'), el('span', null, [n.p, ago(n.d)].filter(Boolean).join(', '))), n.s && el('p', 'ov', n.s));
    bgNews(n);
  } else if (i.kind === 'rain') {
    add(x, el('h1', null, i.d.h1), el('p', 'ov', i.d.p));
    bgPlain();
  }
}
function paintTitle(x, t, f) {
  x.innerHTML = '';
  var place = topPlace(t), badge = inCinema(t) ? 'Nos cinemas' : place ? place + 'º na semana' : '';
  var m = metaLine(t, f, badge);
  var p = f && f.provs[0];
  if (p) add(m, provChip(p));
  add(x, titleArt(t, f), m, el('p', 'ov', t.overview || 'Sem sinopse em português.'));
}
function provChip(p) {
  var c = el('span', 'prov');
  if (p.logo) { var i = new Image(); i.src = IMG + 'w92' + p.logo; i.alt = ''; add(c, i); }
  return add(c, el('span', null, p.name + (p.via ? ' (no ' + p.via + ')' : '')));
}

/* ---------------- destaque: os mais vistos giram sozinhos enquanto ninguém mexe nele */
var heroIdx = 0, heroTimer = null;
function heroPool() { return on('movies') ? trending.filter(function (t) { return t.backdrop; }).slice(0, 8) : []; }
function renderHero() {
  var pool = heroPool(), x = $('info'), bt = $('heroBtns');
  if (!pool.length) {
    if (infoKey === 'hello') return;
    infoKey = 'hello';
    var h = new Date().getHours();
    x.innerHTML = ''; bt.innerHTML = '';
    add(x, el('h1', null, h < 5 ? 'Boa noite' : h < 12 ? 'Bom dia' : h < 18 ? 'Boa tarde' : 'Boa noite'));
    bgPlain();
    return;
  }
  heroIdx = (heroIdx % pool.length + pool.length) % pool.length;
  var t = pool[heroIdx], rtv = rtvButton(t), key = 'hero:' + tkey(t) + (rtv ? 'r' : ''), f = fichas[tkey(t)] && fichas[tkey(t)].now, full = key + (f ? '+' : '');
  if (infoKey === full) return;
  infoKey = full;
  bgTitle(t);
  paintTitle(x, t, f);
  var keep = cur && bt.contains(cur) ? cur.dataset.k : null;
  bt.innerHTML = '';
  if (rtv) add(bt, rtv);
  if (f && f.trailer) add(bt, keyed(button(rtv ? 'tv' : 'play', 'Trailer', function () { openTrailer(f.trailer); }), 'b:tr'));
  add(bt, keyed(button('info', 'Detalhes', function () { openDetail(t); }), 'b:de'), listButton(t));
  var dots = el('div', 'dots');
  pool.forEach(function (_, i) { add(dots, el('i', i === heroIdx ? 'on' : null)); });
  add(bt, dots);
  if (keep) mark(bt.querySelector('[data-k="' + keep + '"]') || bt.querySelector('.f'));
  if (!f) ficha(t).then(function () { if (infoKey === key && heroMode() && !overlays.length) renderHero(); });
}
function find2(list, fn) { return Array.prototype.filter.call(list, fn)[0]; }
function stepHero(d) { heroIdx += d; restartHero(); renderHero(); }
function restartHero() {
  clearInterval(heroTimer);
  heroTimer = setInterval(function () {
    if (overlays.length || document.hidden || !heroMode() || zone === 'hero') return;   // não troca enquanto a pessoa lê
    heroIdx++; renderHero();
  }, 12000);
}

/* ---------------- fileiras */
function renderApps() {
  apps = orderedApps(false);
  fill('apps', rowOn('apps') ? apps.map(function (a) {
    var c = keyed(focusable(appIcon(a, 'app'), function () { openApp(a); }), 'app:' + a.id);
    if (c.classList.contains('hasIcon')) add(c, el('div', 'an', a.name));
    return c;
  }) : []);
}

/** Pôster que se abre: em foco, vira a cena do filme com o nome. n = lugar no Top 10. */
function posterCard(t, n) {
  var c = focusable(el('div', 'po' + (n ? ' n' + (n > 9 ? ' n2' : '') : '')), function () { openDetail(t); });
  c.dataset.k = 'm:' + tkey(t);
  c._info = { kind: 'title', d: t };
  if (n) add(c, el('span', 'num', String(n)));
  var p = el('div', 'pic'), i = new Image();
  i.alt = t.title; i.src = IMG + 'w342' + t.poster;
  add(p, i);
  var wide = el('div', 'wide');
  c._open = function () {   // a cena só é baixada quando o pôster recebe o foco
    if (wide._ok || !t.backdrop) return;
    wide._ok = 1;
    wide.style.backgroundImage = 'linear-gradient(0deg,rgba(0,0,0,.85),rgba(0,0,0,0) 60%),url(' + IMG + 'w780' + t.backdrop + ')';
  };
  if (t.backdrop) add(p, add(wide, el('b', null, t.title), el('span', null, n ? n + 'º lugar na semana' : [t.type === 'tv' ? 'Série' : 'Filme', t.year].filter(Boolean).join(', '))));
  return add(c, p);
}
function renderMovies() {
  fill('trend', rowOn('trend') ? top10().map(function (t, i) { return posterCard(t, i + 1); }) : []);
  fill('cine', rowOn('cine') ? cinemaOnly().map(function (t) { return posterCard(t, 0); }) : []);
  renderMyList();
  showInfoSoon();
  warmSoon();
}

/* artes grandes baixadas antes, uma de cada vez: o pôster abre na hora já na primeira vez */
var warmTimer, warmRun = 0, warmed = {};
function warmSoon() { clearTimeout(warmTimer); warmTimer = setTimeout(warmArt, 4000); }
function warmArt() {
  var run = ++warmRun, l = [], urls = [];
  [rowOn('trend') ? top10() : [], rowOn('cine') ? cinemaOnly() : [], rowOn('list') ? myList.slice(0, 10) : []].forEach(function (g) {
    g.forEach(function (t) { if (!l.some(function (x) { return tkey(x) === tkey(t); })) l.push(t); });
  });
  l.forEach(function (t) { if (t.backdrop) urls.push(IMG + 'w780' + t.backdrop); });
  [nba, football].forEach(function (g) {   // escudos grandes que vão no fundo
    g.slice(0, 12).forEach(function (m) { var s = sides(m); [s.a, s.b].forEach(function (t) { if (t.logo) urls.push(esp(t.logo, 400)); }); });
  });
  l.forEach(function (t) { urls.push(IMG + 'w1280' + (t.backdrop || t.poster), t); });
  function next() {
    if (run !== warmRun || document.hidden || !urls.length) return;   // em outro app: não disputa a internet com o vídeo
    var u = urls.shift();
    if (typeof u !== 'string') {   // depois da arte, a ficha e o logo oficial
      ficha(u).then(function (f) { if (f.logo) urls.unshift(IMG + 'w500' + f.logo.path); next(); });
      return;
    }
    if (warmed[u]) return next();
    var i = new Image();
    i.onload = function () { warmed[u] = 1; next(); };
    i.onerror = next;
    i.src = u;
  }
  next();
}
function renderMyList() { fill('list', rowOn('list') ? myList.map(function (t) { return posterCard(t, 0); }) : []); }

function liveTag(list) {
  var n = list.filter(function (m) { return m.state === 'in'; }).length;
  return n ? el('small', 'lv', n + ' ao vivo') : '';
}
function renderSports() {
  fill('foot', rowOn('foot') ? football.map(function (m) { return gameCard(m); }) : [], liveTag(football));
  fill('nba', rowOn('nba') ? nba.map(function (m) { return gameCard(m); }) : [], liveTag(nba));
  renderNow();
}
function renderNews() {
  var s = find(SECTIONS, function (x) { return x[0] === pref('newsSec', ''); });
  fill('news', rowOn('news') ? news.slice(0, 12).map(newsCard) : [], s && s[0] ? s[1] : 'g1');
}
/** "Agora": seus times, jogos ao vivo, chuva chegando e as primeiras notícias. */
function renderNow() {
  if (!rowOn('now')) return fill('now', []);
  var soon = Date.now() + 4 * 3600000, all = (rowOn('foot') ? football : []).concat(rowOn('nba') ? nba : []);
  var games = all.filter(function (m) { return m.state === 'in' || (m.state === 'pre' && m.tv !== false && m.time < (mine(m) ? Date.now() + 24 * 3600000 : soon)); });
  sortMatches(games);
  var live = games.filter(function (m) { return m.state === 'in'; }).length, items = games.slice(0, 5).map(function (m) { return gameCard(m, true); });
  var r = on('weather') && rainSoon(weather);
  if (r) items.splice(Math.min(1, items.length), 0, rainCard(r));
  if (rowOn('news')) items = items.concat(news.filter(function (n) { return n.img; }).slice(0, 4).map(newsTile));
  fill('now', items, live ? el('small', 'lv', live + (live > 1 ? ' jogos ao vivo' : ' jogo ao vivo')) : '');
}
function rainCard(r) {
  var c = keyed(focusable(el('div', 'rc'), openWeather), 'rain');
  c._info = { kind: 'rain', d: { h1: 'Chuva por volta das ' + r.h + 'h', p: 'Chance de ' + r.rain + '% em ' + weather._city + '. Aperte OK para ver a previsão da semana.' } };
  return add(c, wic(wIconName(r.code, r.day), 110), el('b', null, 'Chuva às ' + r.h + 'h'), el('span', null, r.rain + '% de chance'));
}

/* ================================================================ detalhe do filme ou da série */


var PROVIDER_APPS = [
  [/netflix/i, ['netflix']], [/prime video/i, ['amazon']], [/disney/i, ['com.disney.disneyplus-prod']],
  [/globoplay/i, ['com.globo.globoplay', 'globoplay', 'com.globo.globoplay.webos']], [/hbo|max/i, ['hbo-max', 'com.hbo.hbomax', 'max']],
  [/paramount/i, ['com.paramountplus.app', 'cbs-all-access', 'paramountplus']], [/apple tv/i, ['com.apple.appletv']], [/claro/i, ['now', 'com.claro.clarotvplus']]
];
function appFor(p) {
  var names = [p.name, p.via].filter(Boolean), out = null;
  names.forEach(function (n) {
    PROVIDER_APPS.forEach(function (pa) {
      if (out || !pa[0].test(n)) return;
      out = find(apps, function (a) { return a.ids.some(function (id) { return pa[1].indexOf(id) >= 0; }) || pa[0].test(a.name); }) || null;
    });
  });
  return out;
}

function openDetail(t) {
  var o = openOverlay('dt'), bd = el('div', 'dtBg'), tx = el('div', 'dtTx'), foot = el('div', 'dtFoot');
  var u = IMG + 'w1280' + (t.backdrop || t.poster), im = new Image();
  im.onload = function () { bd.style.backgroundImage = 'url(' + u + ')'; bd.classList.add('on'); };
  im.src = u;
  add(o.el, bd, el('div', 'dtSh'), tx, foot);
  function paint(f) {
    var keep = cur && tx.contains(cur) ? cur.dataset.k : null;
    tx.innerHTML = '';
    add(tx, titleArt(t, f), metaLine(t, f, inCinema(t) ? 'Nos cinemas' : ''), el('p', 'ov', t.overview || 'Sem sinopse em português.'));
    var pv = el('div', 'provs');
    if (!f) add(pv, el('span', 'mu', 'Procurando onde assistir…'));
    else if (f.provs.length) {
      add(pv, el('span', 'mu', 'Assista em'));
      f.provs.slice(0, 4).forEach(function (p) { add(pv, provChip(p)); });
      add(pv, el('span', 'mu src', 'Fonte: JustWatch'));
    } else add(pv, el('span', 'mu', f.failed ? 'Não deu para buscar onde assistir agora.' : inCinema(t) ? 'Em cartaz nos cinemas.' : 'Não está em streaming por assinatura no Brasil.'));
    add(tx, pv);
    var bt = el('div', 'btns');
    var hasRtv = rtvButton(t);
    if (hasRtv) add(bt, hasRtv);
    var used = {};
    ((f && f.provs) || []).forEach(function (p) {
      var a = appFor(p);
      if (!a || used[a.id] || Object.keys(used).length >= 2) return;
      used[a.id] = 1;
      add(bt, keyed(appButton(a, 'Assistir no ' + a.name, function () { closeAll(); openApp(a); }), 'b:' + a.id));
    });
    if (f && f.trailer) add(bt, keyed(button(hasRtv || Object.keys(used).length ? 'tv' : 'play', 'Trailer', function () { openTrailer(f.trailer); }), 'b:tr'));
    add(bt, listButton(t), keyed(button('back', 'Voltar', closeOverlay), 'b:vo'));
    add(tx, bt);
    if (f && f.cast.length) {
      var cs = el('div', 'cast');
      f.cast.slice(0, 5).forEach(function (p) {
        var ph = el('i');
        ph.textContent = p.name.charAt(0);
        if (p.photo) (function (im) { im.alt = ''; im.onerror = function () { im.remove(); }; im.src = IMG + 'w185' + p.photo; add(ph, im); })(new Image());
        add(cs, add(el('div'), ph, add(el('div'), el('b', null, p.name), p.role && el('span', null, p.role.replace(/\s*\(.*?\)/g, '').split(' / ')[0]))));
      });
      add(tx, cs);
    }
    foot.innerHTML = '';
    if (f && f.similar.length) {
      add(foot, el('h2', null, 'Você também pode gostar'));
      var row = el('div', 'track');
      f.similar.forEach(function (x) {
        var c = keyed(focusable(el('div', 'sm'), function () { openDetail(x); }), 's:' + tkey(x));
        c.style.backgroundImage = 'linear-gradient(0deg,rgba(0,0,0,.85),rgba(0,0,0,0) 62%),url(' + IMG + 'w780' + x.backdrop + ')';
        add(row, add(c, el('b', null, x.title)));
      });
      add(foot, row);
    }
    if (overlays[overlays.length - 1] === o && (keep || !cur || !document.body.contains(cur)))
      setFocus(tx.querySelector('[data-k="' + keep + '"]') || bt.firstChild);
  }
  var f = fichas[tkey(t)] && fichas[tkey(t)].now;
  paint(f);
  o.onFocus = function (e) { if (foot.contains(e)) slide(e); };
  o.start();
  if (!f) ficha(t).then(function (f) { if (!o.closed) paint(f); });
}

/* ================================================================ telas por cima (detalhe, jogo, clima, ajustes...) */

var overlays = [];
function openOverlay(cls) {
  var o = { el: el('div', 'over ' + cls), back: cur };
  if (overlays.length) overlays[overlays.length - 1].el.classList.add('hidden');   // a de baixo solta as imagens
  else document.body.classList.add(cls === 'side' ? 'dimmed' : 'covered');
  overlays.push(o);
  o.start = function (e) {
    $('overlays').appendChild(o.el);
    setFocus(e || o.el.querySelector('.f'));
  };
  return o;
}
function closeOverlay() {
  var o = overlays.pop();
  if (!o) return;
  o.closed = true;
  if (o.onClose) o.onClose();
  o.el.remove();
  if (cur) cur.classList.remove('focus');
  cur = null;
  var under = overlays[overlays.length - 1];
  if (under) {
    under.el.classList.remove('hidden');
    setFocus(o.back && under.el.contains(o.back) ? o.back : under.el.querySelector('.f'));
    return;
  }
  document.body.classList.remove('covered', 'dimmed');
  var e = o.back && document.body.contains(o.back) ? o.back : o.back && o.back.dataset.k && find2($('rows').querySelectorAll('.f'), function (x) { return x.dataset.k === o.back.dataset.k; });
  if (e === $('weather')) { zone = 'weather'; mark(e); }
  else if (e && $('heroBtns').contains(e)) { zone = 'hero'; mark(e); }
  else if (e) focusItem(e, true);
  else goHome(true);
  infoKey = '';
  showInfoSoon();
}
function closeAll() { while (overlays.length) closeOverlay(); }

function setFocus(e) {
  if (!e) return;
  mark(e);
  var o = overlays[overlays.length - 1];
  if (o && o.onFocus) o.onFocus(e);
}

/** Setas dentro das telas por cima: vai para o vizinho mais próximo naquela direção. */
function move(dir) {
  var o = overlays[overlays.length - 1];
  if (!o) return mainMove(dir);
  if (!cur || !o.el.contains(cur)) { setFocus(o.el.querySelector('.f')); return; }
  var a = cur.getBoundingClientRect(), best = null, bs = 1e9;
  Array.prototype.forEach.call(o.el.querySelectorAll('.f'), function (e) {
    if (e === cur || !e.offsetParent) return;
    var b = e.getBoundingClientRect(), dx = (b.left + b.right - a.left - a.right) / 2, dy = (b.top + b.bottom - a.top - a.bottom) / 2, s;
    if (dir === 'left' || dir === 'right') {
      if (dir === 'left' ? dx >= -5 : dx <= 5) return;
      if (b.bottom <= a.top + 5 || b.top >= a.bottom - 5) return;   // tem que estar na mesma linha
      s = Math.abs(dx) + Math.abs(dy) * 3;
    } else {
      if (dir === 'up' ? b.bottom > a.top + 12 : b.top < a.bottom - 12) return;
      s = Math.abs(dy) * 4 + Math.abs(b.left - a.left);
    }
    if (s < bs) { bs = s; best = e; }
  });
  if (best) setFocus(best);
}

/* ================================================================ ajustes: painel lateral, com o app visível atrás */

function openSettings() { panel('Ajustes', mainPage); }

/** Uma página do painel. build(add) chama linha()/titulo(); refaz sozinha depois de cada mudança. */
function panel(title, build) {
  var o = openOverlay('side'), box = el('div', 'pn'), list = el('div', 'pnList'), help = el('div', 'pnHelp');
  o.el.classList.toggle('sub', overlays.length > 1);
  add(o.el, add(box, el('h1', null, title), add(el('div', 'pnView'), list), help));
  var P = {
    o: o, list: list,
    sec: function (t) { add(list, el('div', 'pnSec', t)); },
    note: function (t) { add(list, el('p', 'pnNote', t)); },
    row: function (icon, label, value, act) {
      var r = focusable(el('div', 'pnRow'), act || function () { });
      if (icon) add(r, typeof icon === 'string' ? ic(icon, 34) : icon);
      add(r, el('span', 'l', label), value == null ? null : typeof value === 'string' ? el('span', 'v', value) : value);
      add(list, r);
      return r;
    },
    check: function (icon, label, is, act) { var r = P.row(icon, label, el('span', 'sw' + (is ? ' on' : '')), act); return r; },
    help: function (t) { help.textContent = t || ''; },
    redraw: function () {
      var all = list.querySelectorAll('.f'), i = Math.max(0, Array.prototype.indexOf.call(all, cur));
      list.innerHTML = '';
      build(P);
      all = list.querySelectorAll('.f');
      setFocus(all[Math.min(i, all.length - 1)]);
    }
  };
  o.onFocus = function (e) {
    var view = list.parentNode.clientHeight, y = o.y || 0, top = e.offsetTop, h = e.offsetHeight;
    if (top - y < 60) y = Math.max(0, top - 60);
    if (top + h - y > view - 20) y = top + h - view + 20;
    if (e === list.querySelector('.f')) y = 0;
    o.y = y;
    list.style.transform = 'translateY(' + (-y) + 'px)';
  };
  build(P);
  o.start();
  o.P = P;
  return P;
}
/** Volta para a página anterior e mostra os valores novos. */
function backAndRedraw() {
  closeOverlay();
  var o = overlays[overlays.length - 1];
  if (o && o.P) o.P.redraw();
}

var IDLE = [['2', 'Depois de 2 min'], ['4', 'Depois de 4 min'], ['10', 'Depois de 10 min'], ['0', 'Desligado']];
function cycle(list, v) { var i = 0; list.forEach(function (x, k) { if (x[0] === v) i = k; }); return list[(i + 1) % list.length][0]; }
function label(list, v) { var x = find(list, function (o) { return o[0] === v; }); return x ? x[1] : list[0][1]; }

function mainPage(P) {
  var shown = rowOrder().filter(rowOn).length;
  P.sec('Tela inicial');
  P.row('rows', 'Fileiras', shown + ' na tela', rowsPage);
  P.row('grid', 'Seus apps', orderedApps(false).length + ' na tela', appsPage);
  P.row('star', 'Meus times', myTeams.length ? myTeams.length + (myTeams.length > 1 ? ' escolhidos' : ' escolhido') : 'Escolher', teamsPage);
  P.check('ball', 'Avisar quando meu time jogar', on('alerts'), function () { setPref('alerts', on('alerts') ? '0' : '1'); P.redraw(); });
  P.row('news', 'Notícias', label(SECTIONS, pref('newsSec', '')), newsPage);
  P.sec('Descanso de tela');
  P.row('moonui', 'Modo ambiente', label(IDLE, pref('idle', '4')), function () { setPref('idle', cycle(IDLE, pref('idle', '4'))); P.redraw(); });
  P.row('eye', 'Ver agora', null, function () { closeAll(); openAmbient(); });
  P.sec('Aparelho');
  P.check('home', 'Clima no topo', on('weather'), function () { setPref('weather', on('weather') ? '0' : '1'); renderWeather(); renderNow(); if (on('weather')) loadWeather(); P.redraw(); });
  P.row('pin', 'Cidade do clima', pref('city', '') || 'Automática', cityPage);
  P.row('refresh', 'Atualizar tudo', null, function () { closeAll(); toast('Atualizando…'); refreshAll(true); });
  P.row('info', 'Sobre e créditos', 'Versão ' + VERSION(), openAbout);
}

/** Lista com ordem e interruptor: OK pega e solta, ▲▼ movem, ◀▶ mostram ou escondem. */
function orderPage(title, get, done) {
  var items = get(), held = -1, P = panel(title, function (P) {
    items.forEach(function (it, i) {
      var r = P.check(it.icon, it.name, it.on, function () { held = held === i ? -1 : i; P.redraw(); });
      if (!it.on) r.classList.add('off');
      if (held === i) r.classList.add('held');
    });
    P.help(held < 0 ? 'OK pega para mudar de lugar. Setas para os lados mostram ou escondem.' : 'Cima e baixo mudam de lugar. OK solta.');
  });
  P.o.onKey = function (k) {
    var i = Array.prototype.indexOf.call(P.list.querySelectorAll('.f'), cur), n;
    if (k === 37 || k === 39) { items[i].on = !items[i].on; done(items); P.redraw(); return true; }
    if (held >= 0 && (k === 38 || k === 40)) {
      n = i + (k === 38 ? -1 : 1);
      if (n < 0 || n >= items.length) return true;
      var t = items[i]; items[i] = items[n]; items[n] = t;
      held = n;
      done(items);
      P.redraw();
      setFocus(P.list.querySelectorAll('.f')[n]);
      return true;
    }
    if (held >= 0 && (k === 461 || k === 27 || k === 8)) { held = -1; P.redraw(); return true; }
    return false;
  };
  P.o.onBack = backAndRedraw;
}
function rowsPage() {
  var ICON = { apps: 'grid', now: 'bolt', trend: 'star', cine: 'tv', list: 'check', foot: 'ball', nba: 'basket', news: 'news' };
  orderPage('Fileiras', function () {
    return rowOrder().map(function (id) { return { id: id, icon: ICON[id], name: find(ROWS, function (r) { return r[0] === id; })[1], on: rowOn(id) }; });
  }, function (items) {
    try { localStorage.setItem('p_roworder', JSON.stringify(items.map(function (x) { return x.id; }))); } catch (e) { }
    items.forEach(function (x) { if (x.on !== rowOn(x.id)) { setRowOn(x.id, x.on); last = {}; } });
    orderRows();
    renderApps(); renderMovies(); renderSports(); renderNews(); renderNow();
    refreshAll(false);
  });
}
function appsPage() {
  orderPage('Seus apps', function () {
    return orderedApps(true).map(function (a) { return { id: a.id, icon: appIcon(a, 'mini'), name: a.name, on: appShownId(a.id, a.def) }; });
  }, function (items) {
    try { localStorage.setItem('p_apporder', JSON.stringify(items.map(function (x) { return x.id; }))); } catch (e) { }
    items.forEach(function (x) { setAppPref(x.id, x.on ? 1 : 0); });
    renderApps();
  });
}
function teamsPage() {
  var P = panel('Meus times', function (P) {
    if (myTeams.length) {
      P.sec('Você segue');
      myTeams.slice().forEach(function (t) { P.check(logoImg(t, 80, 'mini'), t.name, true, function () { toggleTeam(t); P.redraw(); }); });
    }
    P.sec('Adicionar');
    P.row('ball', 'Brasileirão Série A', null, function () { teamList('Série A', 'A'); });
    P.row('ball', 'Brasileirão Série B', null, function () { teamList('Série B', 'B'); });
    P.row('basket', 'NBA', null, function () { teamList('NBA', 'N'); });
    P.note('Para seguir um time de fora do Brasil, abra um jogo dele na fileira Futebol e escolha Seguir.');
  });
  P.o.onBack = backAndRedraw;
}
function teamList(title, k) {
  var P = panel(title, function (P) {
    TEAMS[k].slice().sort(function (a, b) { return a[1].localeCompare(b[1]); }).forEach(function (d) {
      var s = k === 'N' ? 'n' : 'f', t = { k: s + d[0], id: d[0], name: d[1], logo: teamLogo(s, d[0], d[2]), c: d[3], ca: d[4] };
      P.check(logoImg(t, 80, 'mini'), t.name, isMine(t), function () { toggleTeam(t); P.redraw(); });
    });
  });
  P.o.onBack = backAndRedraw;
}
function newsPage() {
  var P = panel('Notícias', function (P) {
    SECTIONS.forEach(function (s) {
      P.row('news', s[1], pref('newsSec', '') === s[0] ? 'Escolhido' : null, function () { setPref('newsSec', s[0]); backAndRedraw(); loadNews(); });
    });
  });
  P.o.onBack = backAndRedraw;
}
function cityPage() {
  var P = panel('Cidade do clima', function (P) {
    var i = el('input');
    i.value = pref('city', ''); i.placeholder = 'Ex.: Belo Horizonte'; i.setAttribute('aria-label', 'Cidade do clima');
    add(P.list, focusable(i, function () { i.focus(); }));
    function save(v) { 
      var old = pref('city', '');
      setPref('city', v); backAndRedraw();
      toast(v ? 'Buscando o clima de ' + v + '…' : 'A cidade será detectada pela internet.');
      loadWeather(function () { setPref('city', old); if (v) toast('Não achei ' + v + '. Confira o nome e a internet.', 6000); });
    }
    P.row('check', 'Usar esta cidade', null, function () { save(i.value.trim()); });
    P.row('pin', 'Detectar pela internet', null, function () { save(''); });
  });
  P.o.onBack = backAndRedraw;
}

function VERSION() { return (window.LISINHO_BOOT && window.LISINHO_BOOT.v) || APPV || ''; }
var APPV = '';
var TMDB_LOGO = '<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" viewBox="0 0 273.42 35.52"><defs><style>.cls-1{fill:url(#linear-gradient);}</style><linearGradient id="linear-gradient" y1="17.76" x2="273.42" y2="17.76" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#90cea1"/><stop offset="0.56" stop-color="#3cbec9"/><stop offset="1" stop-color="#00b3e5"/></linearGradient></defs><g id="Layer_2" data-name="Layer 2"><g id="Layer_1-2" data-name="Layer 1"><path class="cls-1" d="M191.85,35.37h63.9A17.67,17.67,0,0,0,273.42,17.7h0A17.67,17.67,0,0,0,255.75,0h-63.9A17.67,17.67,0,0,0,174.18,17.7h0A17.67,17.67,0,0,0,191.85,35.37ZM10.1,35.42h7.8V6.92H28V0H0v6.9H10.1Zm28.1,0H46V8.25h.1L55.05,35.4h6L70.3,8.25h.1V35.4h7.8V0H66.45l-8.2,23.1h-.1L50,0H38.2ZM89.14.12h11.7a33.56,33.56,0,0,1,8.08,1,18.52,18.52,0,0,1,6.67,3.08,15.09,15.09,0,0,1,4.53,5.52,18.5,18.5,0,0,1,1.67,8.25,16.91,16.91,0,0,1-1.62,7.58,16.3,16.3,0,0,1-4.38,5.5,19.24,19.24,0,0,1-6.35,3.37,24.53,24.53,0,0,1-7.55,1.15H89.14Zm7.8,28.2h4a21.66,21.66,0,0,0,5-.55A10.58,10.58,0,0,0,110,26a8.73,8.73,0,0,0,2.68-3.35,11.9,11.9,0,0,0,1-5.08,9.87,9.87,0,0,0-1-4.52,9.17,9.17,0,0,0-2.63-3.18A11.61,11.61,0,0,0,106.22,8a17.06,17.06,0,0,0-4.68-.63h-4.6ZM133.09.12h13.2a32.87,32.87,0,0,1,4.63.33,12.66,12.66,0,0,1,4.17,1.3,7.94,7.94,0,0,1,3,2.72,8.34,8.34,0,0,1,1.15,4.65,7.48,7.48,0,0,1-1.67,5,9.13,9.13,0,0,1-4.43,2.82V17a10.28,10.28,0,0,1,3.18,1,8.51,8.51,0,0,1,2.45,1.85,7.79,7.79,0,0,1,1.57,2.62,9.16,9.16,0,0,1,.55,3.2,8.52,8.52,0,0,1-1.2,4.68,9.32,9.32,0,0,1-3.1,3A13.38,13.38,0,0,1,152.32,35a22.5,22.5,0,0,1-4.73.5h-14.5Zm7.8,14.15h5.65a7.65,7.65,0,0,0,1.78-.2,4.78,4.78,0,0,0,1.57-.65,3.43,3.43,0,0,0,1.13-1.2,3.63,3.63,0,0,0,.42-1.8A3.3,3.3,0,0,0,151,8.6a3.42,3.42,0,0,0-1.23-1.13A6.07,6.07,0,0,0,148,6.9a9.9,9.9,0,0,0-1.85-.18h-5.3Zm0,14.65h7a8.27,8.27,0,0,0,1.83-.2,4.67,4.67,0,0,0,1.67-.7,3.93,3.93,0,0,0,1.23-1.3,3.8,3.8,0,0,0,.47-1.95,3.16,3.16,0,0,0-.62-2,4,4,0,0,0-1.58-1.18,8.23,8.23,0,0,0-2-.55,15.12,15.12,0,0,0-2.05-.15h-5.9Z"/></g></g></svg>';
function openAbout() {
  var o = openOverlay('about'), g = el('div', 'abGrid'), lg = el('div', 'abTmdb');
  lg.innerHTML = TMDB_LOGO;
  function item(h, p) { add(g, add(el('div'), h, el('p', null, p))); }
  item(lg, 'Este produto usa a API do TMDB, mas não é endossado nem certificado pelo TMDB. De lá vêm os filmes, as séries e as imagens.');
  item(el('h3', null, 'JustWatch'), 'Onde assistir: dados fornecidos pelo JustWatch, por meio do TMDB.');
  item(el('h3', null, 'ESPN'), 'Jogos, placares, escudos e fotos dos jogadores.');
  item(el('h3', null, 'g1'), 'Manchetes e fotos pelo RSS público do g1.');
  item(el('h3', null, 'Open-Meteo'), 'Previsão do tempo, licença CC BY 4.0.');
  item(el('h3', null, 'Barlow'), 'Fonte de Jeremy Tribby, licença SIL Open Font 1.1.');
  add(o.el, el('h1', null, 'Sobre o Lisinho'), el('p', 'abV', 'Versão ' + VERSION() + ' para LG. Projeto aberto em github.com/littlerogger/lisinho-tv'), g, add(el('div', 'btns'), button('back', 'Voltar', closeOverlay)));
  o.start();
}

/* ================================================================ modo ambiente */

var amb = null;
function openAmbient() {
  if (amb) return;
  var pool = heroPool().concat(on('movies') ? cinemaOnly().filter(function (t) { return t.backdrop; }).slice(0, 6) : []), i = Math.floor(Math.random() * Math.max(1, pool.length));
  var box = $('ambient'), pic = [el('div', 'amBg'), el('div', 'amBg')], top = 0, clk = el('div', 'amClk'), sub = el('div', 'amSub'), side = el('div', 'amSide'), n = 0;
  box.innerHTML = '';
  add(box, pic[0], pic[1], el('div', 'amSh'), add(el('div', 'amL'), clk, sub), side);
  box.classList.remove('hidden');
  document.body.classList.add('ambient');
  function art() {
    var t = pool[i++ % Math.max(1, pool.length)];
    paintSide(t);
    if (!t) return;
    var u = IMG + 'w1280' + t.backdrop, im = new Image();
    im.onload = function () {
      if (!amb) return;
      var a = pic[top], b = pic[top = 1 - top];
      b.style.backgroundImage = 'url(' + u + ')';
      b.classList.add('on'); a.classList.remove('on');
      setTimeout(function () { if (amb && pic[top] !== a) a.style.backgroundImage = ''; }, 2500);
    };
    im.src = u;
  }
  function paintSide(t) {
    side.innerHTML = '';
    var all = sortMatches(football.concat(nba).filter(function (m) { return m.state === 'in'; })), m = all[0];
    if (m) {
      var s = sides(m);
      add(side, add(el('div', 'amG'), logoImg(s.a, 120), el('b', null, (s.a.s || 0) + ' x ' + (s.b.s || 0)), logoImg(s.b, 120)), el('div', null, gameStatus(m) + ', ' + m.league));
    }
    if (t) add(side, el('div', 'amT', 'Na tela: ' + t.title));
  }
  function clock() {
    var d = new Date();
    clk.textContent = pad(d.getHours()) + ':' + pad(d.getMinutes());
    sub.innerHTML = '';
    add(sub, el('span', null, cap(DOW_LONG[d.getDay()]) + ', ' + d.getDate() + ' de ' + MON[d.getMonth()]));
    if (weather && on('weather')) add(sub, wic(wIconName(weather.current.weather_code, weather.current.is_day === 1), 46), el('span', null, Math.round(weather.current.temperature_2m) + '° em ' + weather._city));
    // anda alguns pixels por minuto para não marcar a tela
    var k = d.getMinutes() % 8, x = [0, 14, 28, 14, 0, -14, -28, -14][k], y = [0, -10, 0, 10, 20, 10, 0, -10][k];
    box.style.setProperty('--dx', x + 'px'); box.style.setProperty('--dy', y + 'px');
  }
  clock(); art();
  amb = { timer: setInterval(function () { clock(); if (++n % 4 === 0) art(); }, 10000), since: Date.now(), saver: null };
  // pede à TV para não abrir o descanso de tela dela por cima; depois de 2 horas, deixa abrir
  amb.saver = luna('luna://com.webos.service.tvpower/power/registerScreenSaverRequest', { subscribe: true, clientName: 'com.lisinho.lg' }, function (r) {
    if (r && r.state === 'Active' && amb && Date.now() - amb.since < 2 * 3600000)
      luna('luna://com.webos.service.tvpower/power/responseScreenSaverRequest', { clientName: 'com.lisinho.lg', ack: false, timestamp: r.timestamp });
  });
}
function closeAmbient() {
  if (!amb) return;
  clearInterval(amb.timer);
  try { amb.saver && amb.saver.cancel(); } catch (e) { }
  amb = null;
  $('ambient').classList.add('hidden');
  $('ambient').innerHTML = '';
  document.body.classList.remove('ambient');
}

/* ================================================================ controle remoto */

var lastKey = Date.now();
function back() {
  var o = overlays[overlays.length - 1];
  if (document.activeElement && document.activeElement.tagName === 'INPUT') { document.activeElement.blur(); return; }
  if (o) { if (o.onBack) o.onBack(); else closeOverlay(); return; }
  goHome();
}
document.addEventListener('keydown', function (ev) {
  var k = ev.keyCode, act = document.activeElement, typing = act && act.tagName === 'INPUT';
  lastKey = Date.now();
  if (pointer) { pointer = false; document.body.classList.remove('pointer'); }
  if (amb) { closeAmbient(); ev.preventDefault(); return; }
  if (typing && (k === 37 || k === 39 || (k >= 48 && k <= 90) || k === 8)) return;   // o teclado da TV cuida
  if (typing && k === 13) { act.blur(); ev.preventDefault(); return; }
  if (typing && (k === 38 || k === 40)) act.blur();
  var o = overlays[overlays.length - 1];
  if (o && o.onKey && o.onKey(k)) { ev.preventDefault(); return; }
  if (k === 37) move('left');
  else if (k === 38) move('up');
  else if (k === 39) move('right');
  else if (k === 40) move('down');
  else if (k === 13) { if (cur && cur._act) cur._act(); }
  else if (k === 461 || k === 27 || k === 8) back();
  else return;
  ev.preventDefault();
});

/* Magic Remote: passar o ponteiro só marca o item (a tela não anda); a rodinha troca de fileira. */
function target(ev) {
  var e = ev.target.closest && ev.target.closest('.f'), o = overlays[overlays.length - 1];
  return e && (o ? o.el.contains(e) : $('main').contains(e)) ? e : null;
}
function pointAt(e) {
  if (overlays.length) { mark(e); return; }
  if (e === $('weather')) { zone = 'weather'; mark(e); }
  else if ($('heroBtns').contains(e)) { zone = 'hero'; mark(e); }
  else { mark(e); e.parentNode.parentNode.mem = e; }
}
document.addEventListener('mousemove', function (ev) {
  lastKey = Date.now();
  if (amb) { if (Date.now() - amb.since > 1500) closeAmbient(); return; }
  if (!pointer) { pointer = true; document.body.classList.add('pointer'); }
  var e = target(ev);
  if (e && e !== cur) pointAt(e);
});
document.addEventListener('click', function (ev) {
  if (amb) { closeAmbient(); return; }
  var e = target(ev);
  if (e && e._act) { pointAt(e); if (!overlays.length && zone !== 'weather' && zone !== 'hero') { zone = 'row'; curRow = e.parentNode.parentNode; } e._act(); }
});
var wheelAt = 0;
document.addEventListener('wheel', function (ev) {
  lastKey = Date.now();
  if (amb || Date.now() - wheelAt < 260) return;
  wheelAt = Date.now();
  var was = pointer;
  pointer = false;
  move(ev.deltaY > 0 ? 'down' : 'up');
  pointer = was;
});

/* ================================================================ ciclo de atualização */

var last = {};
function due(k, ms, force) {
  if (force || !last[k] || Date.now() - last[k] > ms) { last[k] = Date.now(); return true; }
  return false;
}
var oldAppsTried = false;
function refreshAll(force) {
  if (force) last.footDays = 0;
  if (on('weather') && due('weather', 30 * 60000, force)) loadWeather();
  if (on('movies') && due('movies', 6 * 3600000, force)) loadMovies();
  if (rowOn('foot') && due('football', anyLive(football) ? 2 * 60000 : 15 * 60000, force)) { loadFootball().then(loadNextGames); }
  if (rowOn('nba') && due('nba', anyLive(nba) ? 2 * 60000 : 15 * 60000, force)) loadNba();
  if (rowOn('news') && due('news', 20 * 60000, force)) loadNews();
  // lista guardada no formato antigo (sem os ícones de reserva): busca de novo já
  var old = !oldAppsTried && (tvAppsCached() || []).some(function (a) { return !a.icons; });
  if (old) oldAppsTried = true;
  if (due('tvapps', 6 * 3600000, force) || old) syncTvApps(force);
}

function fromCache() {
  var c;
  if ((c = cached('weather')) && c.v && c.v.current) weather = c.v;
  if ((c = cached('trending'))) trending = titles(c.v, 'movie');
  if ((c = cached('cinema'))) cinema = titles(c.v, 'movie');
  if ((c = cached('footNow'))) footNow = c.v || [];
  if ((c = cached('footDays'))) footDays = c.v || [];
  if ((c = cached('nba2'))) nba = mergeMatches([c.v], 14, 48);
  if ((c = cached('news2'))) news = c.v || [];
  ['football', 'nba', 'news'].forEach(function (k) { localStorage.removeItem(k); });   // formatos antigos: liberam espaço
  football = mergeMatches([footNow, footDays, myTeams.map(function (t) { return nextGames[t.k] && nextGames[t.k].m; }).filter(Boolean)], 6, 168).slice(0, 30);
  renderWeather(); renderApps(); renderMovies(); renderSports(); renderNews(); renderNow();
}

function tick() {
  var d = new Date();
  $('clock').textContent = pad(d.getHours()) + ':' + pad(d.getMinutes());
  $('dow').textContent = cap(DOW_LONG[d.getDay()]);
  $('date').textContent = d.getDate() + ' de ' + MON[d.getMonth()];
}

/* ================================================================ atualização pela última Release */

var updPending = false;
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
  if (updPending && !overlays.length && Date.now() - lastKey > 2 * 60000) location.reload();
}, 30000);

function init() {
  buildMain();
  tick();
  setInterval(tick, 10000);
  fromCache();
  goHome(true);
  showInfo();
  restartHero();
  getJSON('appinfo.json').then(function (i) { APPV = i.version; }).catch(function () { });
  refreshAll(true);
  setInterval(function () { refreshAll(false); warnSoon(); }, 60000);
  setInterval(function () {
    var min = +pref('idle', '4');
    if (!min || amb || document.hidden || Date.now() - lastKey < min * 60000) return;
    closeAll();
    openAmbient();
  }, 5000);
  document.addEventListener('visibilitychange', function () {
    if (document.hidden) { closeAmbient(); return; }
    lastKey = Date.now();
    warmSoon();
    refreshAll(false);   // ao voltar para o app (ex.: depois de fechar o RTV), atualiza o que estiver vencido
    checkUpdate();
  });
  // atualização: o carregador (index.html) só confere ao abrir; como a tela inicial quase nunca fecha,
  // o próprio app confere a cada 30 min e ao voltar para a tela, e recarrega quando ninguém está usando
  setInterval(checkUpdate, 30 * 60000);
  setTimeout(checkUpdate, 60000);
  document.addEventListener('webOSRelaunch', function () { closeAmbient(); closeAll(); goHome(); });
}

init();
