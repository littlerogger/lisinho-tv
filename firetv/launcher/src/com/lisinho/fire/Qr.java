package com.lisinho.fire;

import android.graphics.Bitmap;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** QR code (modo byte, correção M, máscara 0), pela norma ISO/IEC 18004. Mesmo código da LG. */
final class Qr {
    private Qr() { }

    private static final int[] ECC = {0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26};
    private static final int[] BLK = {0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16};

    private static int raw(int v) {
        int r = (16 * v + 128) * v + 64;
        if (v >= 2) { int n = v / 7 + 2; r -= (25 * n - 10) * n - 55; if (v >= 7) r -= 36; }
        return r / 8;
    }
    private static int cap(int v) { return raw(v) - ECC[v] * BLK[v]; }
    private static int mul(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) { z = (z << 1) ^ ((z >>> 7) * 0x11D); z ^= ((y >>> i) & 1) * x; }
        return z;
    }

    static boolean[][] matrix(String text) {
        byte[] in = text.getBytes(StandardCharsets.UTF_8);
        int ver = 1;
        while (ver <= 20 && cap(ver) < in.length + (ver < 10 ? 2 : 3)) ver++;
        if (ver > 20) return null;
        int size = ver * 4 + 17, room = cap(ver);

        // dados
        int[] data = new int[room];
        int[] pos = {0};
        put(data, pos, 4, 4);
        put(data, pos, in.length, ver < 10 ? 8 : 16);
        for (byte b : in) put(data, pos, b & 255, 8);
        pos[0] = Math.min(room * 8, pos[0] + 4);
        for (int i = (pos[0] + 7) / 8, p = 0xEC; i < room; i++, p ^= 0xEC ^ 0x11) data[i] = p;

        // correção de erro (Reed-Solomon)
        int deg = ECC[ver], root = 1;
        int[] div = new int[deg];
        div[deg - 1] = 1;
        for (int i = 0; i < deg; i++) {
            for (int j = 0; j < deg; j++) { div[j] = mul(div[j], root); if (j + 1 < deg) div[j] ^= div[j + 1]; }
            root = mul(root, 2);
        }
        int nb = BLK[ver], total = raw(ver), nshort = nb - total % nb, slen = total / nb;
        List<int[]> blocks = new ArrayList<>();
        for (int i = 0, k = 0; i < nb; i++) {
            int len = slen - deg + (i < nshort ? 0 : 1);
            int[] b = new int[slen + 1], e = new int[deg];
            for (int j = 0; j < len; j++) {
                b[j] = data[k + j];
                int f = b[j] ^ e[0];
                System.arraycopy(e, 1, e, 0, deg - 1);
                e[deg - 1] = 0;
                for (int q = 0; q < deg; q++) e[q] ^= mul(div[q], f);
            }
            k += len;
            System.arraycopy(e, 0, b, slen - deg + 1, deg);
            blocks.add(b);
        }
        int[] all = new int[total];
        for (int i = 0, n = 0; i <= slen; i++)
            for (int j = 0; j < nb; j++) if (i != slen - deg || j >= nshort) all[n++] = blocks.get(j)[i];

        // desenho
        boolean[][] m = new boolean[size][size], f = new boolean[size][size];
        for (int i = 0; i < size; i++) { set(m, f, 6, i, i % 2 == 0); set(m, f, i, 6, i % 2 == 0); }
        int[][] corners = {{3, 3}, {size - 4, 3}, {3, size - 4}};
        for (int[] c : corners) for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
            int d = Math.max(Math.abs(dx), Math.abs(dy)), x = c[0] + dx, y = c[1] + dy;
            if (x >= 0 && x < size && y >= 0 && y < size) set(m, f, x, y, d != 2 && d != 4);
        }
        if (ver > 1) {
            int na = ver / 7 + 2, step = (int) Math.ceil((size - 13) / (na * 2 - 2.0)) * 2;
            int[] al = new int[na];
            al[0] = 6;
            for (int i = na - 1, p = size - 7; i > 0; i--, p -= step) al[i] = p;
            for (int i = 0; i < na; i++) for (int j = 0; j < na; j++) {
                if ((i == 0 && j == 0) || (i == 0 && j == na - 1) || (i == na - 1 && j == 0)) continue;
                for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++)
                    set(m, f, al[i] + dx, al[j] + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
            }
        }
        int fmt = 0x5412;   // correção M + máscara 0
        for (int i = 0; i < 6; i++) set(m, f, 8, i, bit(fmt, i));
        set(m, f, 8, 7, bit(fmt, 6)); set(m, f, 8, 8, bit(fmt, 7)); set(m, f, 7, 8, bit(fmt, 8));
        for (int i = 9; i < 15; i++) set(m, f, 14 - i, 8, bit(fmt, i));
        for (int i = 0; i < 8; i++) set(m, f, size - 1 - i, 8, bit(fmt, i));
        for (int i = 8; i < 15; i++) set(m, f, 8, size - 15 + i, bit(fmt, i));
        set(m, f, 8, size - 8, true);
        if (ver >= 7) {
            int rem = ver;
            for (int i = 0; i < 12; i++) rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
            int vb = ver << 12 | rem;
            for (int i = 0; i < 18; i++) { int a = size - 11 + i % 3, b = i / 3; set(m, f, a, b, bit(vb, i)); set(m, f, b, a, bit(vb, i)); }
        }
        for (int k = size - 1, i = 0; k >= 1; k -= 2) {
            if (k == 6) k = 5;
            for (int v = 0; v < size; v++) for (int j = 0; j < 2; j++) {
                int x = k - j, y = ((k + 1) & 2) == 0 ? size - 1 - v : v;
                if (f[y][x]) continue;
                boolean b = i < total * 8 && ((all[i >>> 3] >>> (7 - (i & 7))) & 1) == 1;
                i++;
                m[y][x] = b ^ ((x + y) % 2 == 0);
            }
        }
        return m;
    }
    private static boolean bit(int v, int i) { return ((v >>> i) & 1) == 1; }
    private static void set(boolean[][] m, boolean[][] f, int x, int y, boolean v) { m[y][x] = v; f[y][x] = true; }
    private static void put(int[] d, int[] pos, int v, int n) {
        for (int i = n - 1; i >= 0; i--, pos[0]++) if (((v >>> i) & 1) == 1) d[pos[0] >> 3] |= 128 >> (pos[0] & 7);
    }

    /** Imagem com margem branca, em quadradinhos inteiros. */
    static Bitmap bitmap(String text, int px) {
        boolean[][] m = matrix(text);
        if (m == null) return null;
        int n = m.length + 8, k = Math.max(2, (int) Math.ceil(px / (double) n)), w = n * k;
        int[] p = new int[w * w];
        for (int y = 0; y < w; y++) for (int x = 0; x < w; x++) {
            int a = x / k - 4, b = y / k - 4;
            p[y * w + x] = a >= 0 && b >= 0 && a < m.length && b < m.length && m[b][a] ? 0xFF000000 : 0xFFFFFFFF;
        }
        return Bitmap.createBitmap(p, w, w, Bitmap.Config.RGB_565);
    }
}
