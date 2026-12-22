package com.lisinho.fire;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** HTTP simples + cache de texto em disco. Sem bibliotecas externas. */
final class Net {
    private Net() { }

    static final String UA = "Mozilla/5.0 (Linux; Android 11; AFTKM) LisinhoFire/1.0";

    static byte[] bytes(String url, String bearer) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", UA);
        if (bearer != null) c.setRequestProperty("Authorization", "Bearer " + bearer);
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            byte[] body = in == null ? new byte[0] : readAll(in);
            if (code >= 400) throw new IOException("HTTP " + code + " em " + url);
            return body;
        } finally {
            c.disconnect();
        }
    }

    static String text(String url, String bearer) throws IOException {
        return new String(bytes(url, bearer), StandardCharsets.UTF_8);
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(16 * 1024);
        byte[] buf = new byte[16 * 1024];
        int n;
        try {
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            in.close();
        }
        return out.toByteArray();
    }

    // ------------------------------------------------------------ cache de texto

    static final class Store {
        final File dir;

        Store(File dir) {
            this.dir = dir;
            dir.mkdirs();
        }

        File file(String name) { return new File(dir, name + ".txt"); }

        String read(String name) {
            File f = file(name);
            if (f.length() == 0) return null;   // não existe, ou ficou vazio porque a TV saiu da tomada
            try {
                return new String(readAll(new FileInputStream(f)), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return null;
            }
        }

        void write(String name, String text) {
            File tmp = new File(dir, name + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(text.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                return;
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(file(name));
        }

        /** Idade em ms (Long.MAX_VALUE se não existe). */
        long age(String name) {
            File f = file(name);
            return f.length() > 0 ? System.currentTimeMillis() - f.lastModified() : Long.MAX_VALUE;
        }

        void delete(String name) {
            //noinspection ResultOfMethodCallIgnored
            file(name).delete();
        }
    }
}
