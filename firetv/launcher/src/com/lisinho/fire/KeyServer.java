package com.lisinho.fire;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Mini servidor na rede de casa para colar a chave do TMDB pelo navegador do celular/PC,
 * em vez de digitar com o controle. Só fica ligado enquanto a janela "Receber pelo
 * celular" estiver aberta na TV, e só aceita o envio com o código de 4 dígitos mostrado na tela.
 */
final class KeyServer {

    interface Listener { void onReceived(String key, String city); }

    static final int PORT = 8765;

    final String pin = String.format(Locale.ROOT, "%04d", new SecureRandom().nextInt(10000));
    private final Listener listener;
    private ServerSocket server;
    private volatile boolean running;

    KeyServer(Listener l) { listener = l; }

    void start() throws Exception {
        server = new ServerSocket(PORT);
        running = true;
        Thread t = new Thread(this::loop, "lisinho-keyserver");
        t.setDaemon(true);
        t.start();
    }

    void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) { }
    }

    private void loop() {
        while (running) {
            try (Socket s = server.accept()) {
                s.setSoTimeout(8000);
                handle(s);
            } catch (Exception ignored) { /* conexão ruim ou servidor fechado */ }
        }
    }

    private void handle(Socket s) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        String first = in.readLine();
        if (first == null) return;
        int length = 0;
        for (String h; (h = in.readLine()) != null && !h.isEmpty(); ) {
            if (h.toLowerCase(Locale.ROOT).startsWith("content-length:")) length = Integer.parseInt(h.substring(15).trim());
        }
        if (first.startsWith("POST")) {
            char[] buf = new char[Math.min(length, 8192)];
            int read = 0;
            while (read < buf.length) {
                int n = in.read(buf, read, buf.length - read);
                if (n < 0) break;
                read += n;
            }
            Map<String, String> f = form(new String(buf, 0, read));
            String key = f.getOrDefault("key", "").trim();
            if (!pin.equals(f.getOrDefault("pin", "").trim())) {
                reply(s, page("Código errado", "<p>O código não confere com o que aparece na TV.</p><p><a href='/'>Tentar de novo</a></p>"));
            } else if (key.length() < 20) {
                reply(s, page("Chave inválida", "<p>Cole a chave inteira do TMDB.</p><p><a href='/'>Tentar de novo</a></p>"));
            } else {
                reply(s, page("Pronto!", "<p>Chave recebida. Pode olhar para a TV 📺</p>"));
                listener.onReceived(key, f.getOrDefault("city", "").trim());
            }
        } else {
            reply(s, page("Lisinho Fire", "<form method='post'>"
                    + "<label>Código que aparece na TV</label><input name='pin' inputmode='numeric' maxlength='4' required autofocus>"
                    + "<label>Chave do TMDB</label><textarea name='key' rows='3' required placeholder='Cole aqui a Chave da API ou o Token'></textarea>"
                    + "<label>Cidade do clima (opcional)</label><input name='city' placeholder='Vazio = detectar automático'>"
                    + "<button>Enviar para a TV</button></form>"));
        }
    }

    private static Map<String, String> form(String body) throws Exception {
        Map<String, String> m = new HashMap<>();
        for (String part : body.split("&")) {
            int eq = part.indexOf('=');
            if (eq > 0) m.put(URLDecoder.decode(part.substring(0, eq), "UTF-8"), URLDecoder.decode(part.substring(eq + 1), "UTF-8"));
        }
        return m;
    }

    private static String page(String title, String body) {
        return "<!doctype html><html lang='pt-BR'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'><title>" + title + "</title><style>"
                + "body{font-family:system-ui,sans-serif;background:#0b0f17;color:#eceff4;margin:0;padding:24px;max-width:520px}"
                + "h1{font-size:22px}label{display:block;margin:18px 0 6px;color:#8a94a6;font-size:14px}"
                + "input,textarea{width:100%;box-sizing:border-box;padding:12px;border-radius:10px;border:1px solid #2a3850;"
                + "background:#1c2433;color:#eceff4;font-size:16px}"
                + "button{margin-top:22px;width:100%;padding:14px;border:0;border-radius:10px;background:#4fc3f7;color:#0b0f17;"
                + "font-size:17px;font-weight:700}a{color:#4fc3f7}</style></head><body><h1>" + title + "</h1>" + body + "</body></html>";
    }

    private static void reply(Socket s, String html) throws Exception {
        byte[] b = html.getBytes(StandardCharsets.UTF_8);
        OutputStream o = s.getOutputStream();
        o.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + b.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        o.write(b);
        o.flush();
    }

    /** IP da TV na rede de casa (ex.: 192.168.0.50). */
    static String localIp() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) { }
        return null;
    }
}
