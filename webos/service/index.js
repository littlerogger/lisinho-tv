/* Serviço do Lisinho na TV:
 *  - fetch: baixa um endereço para o app (sites que não liberam acesso direto, como o RSS do g1) */
'use strict';
var Service = require('webos-service');
var http = require('http');
var https = require('https');

var service = new Service('com.lisinho.lg.service');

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
