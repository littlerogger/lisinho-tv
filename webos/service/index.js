/* Serviço do Lisinho na TV:
 *  - fetch:   baixa um endereço para o app (sites que não liberam acesso direto, como o RSS do g1)
 *  - receive: mini página na rede de casa para colar a chave do TMDB pelo celular/PC,
 *             protegida por um código de 4 dígitos mostrado na TV; desliga sozinha em 10 min
 *  - stop:    desliga a página */
'use strict';
var Service = require('webos-service');
var http = require('http');
var https = require('https');
var os = require('os');
var crypto = require('crypto');
var qs = require('querystring');

var service = new Service('com.lisinho.lg.service');
var PORT = 8765;
var server = null, pin = null, subs = [], killTimer = null, keepAlive = null;

function get(url, n, cb) {
  var lib = url.indexOf('https:') === 0 ? https : http;
  lib.get(url, { headers: { 'User-Agent': 'Mozilla/5.0 (Lisinho)' } }, function (res) {
    if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location && n < 4) {
      res.resume();
      return get(res.headers.location, n + 1, cb);
    }
    var chunks = [];
    res.on('data', function (c) { chunks.push(c); });
    res.on('end', function () { cb(null, res.statusCode, Buffer.concat(chunks).toString('utf8')); });
  }).on('error', function (e) { cb(e); });
}

service.register('fetch', function (msg) {
  var url = String(msg.payload.url || '');
  if (!/^https?:\/\//.test(url)) return msg.respond({ returnValue: false, errorText: 'url inválida' });
  get(url, 0, function (err, status, text) {
    if (err || status >= 400) return msg.respond({ returnValue: false, errorText: err ? String(err) : 'HTTP ' + status });
    msg.respond({ returnValue: true, text: text });
  });
});

function localIp() {
  var ifs = os.networkInterfaces();
  for (var n in ifs) {
    for (var i = 0; i < ifs[n].length; i++) {
      var a = ifs[n][i];
      if (a.family === 'IPv4' && !a.internal && /^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(a.address)) return a.address;
    }
  }
  return null;
}

function page(title, body) {
  return '<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">'
    + '<meta name="viewport" content="width=device-width,initial-scale=1"><title>' + title + '</title><style>'
    + 'body{font-family:system-ui,sans-serif;background:#0b0f17;color:#eceff4;margin:0;padding:24px;max-width:520px}'
    + 'h1{font-size:22px}label{display:block;margin:18px 0 6px;color:#8a94a6;font-size:14px}'
    + 'input,textarea{width:100%;box-sizing:border-box;padding:12px;border-radius:10px;border:1px solid #2a3850;'
    + 'background:#1c2433;color:#eceff4;font-size:16px}'
    + 'button{margin-top:22px;width:100%;padding:14px;border:0;border-radius:10px;background:#4fc3f7;color:#0b0f17;'
    + 'font-size:17px;font-weight:700}a{color:#4fc3f7}</style></head><body><h1>' + title + '</h1>' + body + '</body></html>';
}

function stopServer() {
  if (server) { try { server.close(); } catch (e) { } }
  server = null; pin = null;
  clearTimeout(killTimer);
  if (keepAlive) { keepAlive.cancel && keepAlive.cancel(); keepAlive = null; }
  subs.forEach(function (m) { try { m.respond({ returnValue: true, stopped: true }); } catch (e) { } });
  subs = [];
}

function startServer(cb) {
  if (server) return cb(null);
  pin = ('000' + crypto.randomBytes(2).readUInt16BE(0) % 10000).slice(-4);
  server = http.createServer(function (req, res) {
    var send = function (html) {
      res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' });
      res.end(html);
    };
    if (req.method !== 'POST') {
      return send(page('Lisinho', '<form method="post">'
        + '<label>Código que aparece na TV</label><input name="pin" inputmode="numeric" maxlength="4" required autofocus>'
        + '<label>Chave do TMDB</label><textarea name="key" rows="3" required placeholder="Cole aqui a Chave da API ou o Token"></textarea>'
        + '<label>Cidade do clima (opcional)</label><input name="city" placeholder="Vazio = detectar automático">'
        + '<button>Enviar para a TV</button></form>'));
    }
    var body = '';
    req.on('data', function (c) { body += c; if (body.length > 8192) req.destroy(); });
    req.on('end', function () {
      var f = qs.parse(body), key = String(f.key || '').trim();
      if (String(f.pin || '').trim() !== pin) return send(page('Código errado', '<p>O código não confere com o que aparece na TV.</p><p><a href="/">Tentar de novo</a></p>'));
      if (key.length < 20) return send(page('Chave inválida', '<p>Cole a chave inteira do TMDB.</p><p><a href="/">Tentar de novo</a></p>'));
      send(page('Pronto!', '<p>Chave recebida. Pode olhar para a TV 📺</p>'));
      var out = { returnValue: true, key: key, city: String(f.city || '').trim() };
      subs.forEach(function (m) { try { m.respond(out); } catch (e) { } });
      setTimeout(stopServer, 1500);
    });
  });
  server.on('error', function (e) { var s = server; server = null; cb(e); });
  server.listen(PORT, function () {
    // mantém o serviço vivo enquanto a página estiver no ar
    service.activityManager.create('lisinho-receive', function (a) { keepAlive = a; });
    killTimer = setTimeout(stopServer, 10 * 60000);
    cb(null);
  });
}

service.register('receive', function (msg) {
  startServer(function (err) {
    if (err) return msg.respond({ returnValue: false, errorText: String(err) });
    var ip = localIp();
    msg.respond({ returnValue: true, subscribed: !!msg.isSubscription, url: 'http://' + (ip || 'IP-DA-TV') + ':' + PORT, pin: pin });
    if (msg.isSubscription) subs.push(msg);
  });
}, function (msg) {
  subs = subs.filter(function (m) { return m !== msg; });
});

service.register('stop', function (msg) {
  stopServer();
  msg.respond({ returnValue: true });
});
