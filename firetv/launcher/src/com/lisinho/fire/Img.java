package com.lisinho.fire;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Carregador de imagens com cache em memória (LRU) e em disco. */
final class Img {
    private Img() { }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final ExecutorService NOW = Executors.newFixedThreadPool(2);   // o que está em foco não espera a fila das fileiras
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final long DISK_LIMIT = 80L * 1024 * 1024;
    private static final LruCache<String, Bitmap> MEM =
            new LruCache<String, Bitmap>((int) Math.min(24L << 20, Runtime.getRuntime().maxMemory() / 6)) {
                @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
            };
    private static File dir;

    static void init(Context c) {
        dir = new File(c.getCacheDir(), "img");
        dir.mkdirs();
        POOL.execute(Img::trimDisk);
    }

    /** Carrega a imagem em iv, reduzida para ~w x h px. alpha=false usa RGB_565 (metade da memória). */
    static void load(ImageView iv, String url, int w, int h, boolean alpha) { load(iv, url, w, h, alpha, false); }
    static void load(final ImageView iv, final String url, final int w, final int h, final boolean alpha, boolean now) {
        iv.setTag(url);
        if (url == null || url.isEmpty()) {
            iv.setImageDrawable(null);
            return;
        }
        final String key = url + "#" + w;
        Bitmap cached = MEM.get(key);
        if (cached != null) {
            iv.setImageBitmap(cached);
            iv.setAlpha(1f);
            return;
        }
        iv.setImageDrawable(null);
        (now ? NOW : POOL).execute(() -> {
            Bitmap bm = decode(url, w, h, alpha);
            if (bm == null) return;
            MEM.put(key, bm);
            UI.post(() -> {
                if (!url.equals(iv.getTag())) return;
                iv.setAlpha(0f);
                iv.setImageBitmap(bm);
                iv.animate().alpha(1f).setDuration(220).start();
            });
        });
    }

    interface Got { void done(Bitmap b); }

    /** Só busca a imagem (para o fundo, que troca com transição). Se falhar, devolve null. */
    static void get(final String url, final int w, final int h, final boolean alpha, final Got cb) {
        final String key = url + "#" + w;
        Bitmap cached = MEM.get(key);
        if (cached != null) { cb.done(cached); return; }
        NOW.execute(() -> {
            Bitmap bm = decode(url, w, h, alpha);
            if (bm != null) MEM.put(key, bm);
            UI.post(() -> cb.done(bm));
        });
    }

    /** Só deixa a imagem guardada no aparelho, para abrir na hora depois. Devolve false se não deu. */
    static boolean keep(String url) {
        try {
            File f = new File(dir, md5(url));
            if (f.length() == 0) download(url, f);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void download(String url, File f) throws Exception {
        byte[] data = Net.bytes(url, null);
        File tmp = new File(dir, f.getName() + "." + Thread.currentThread().getId() + ".tmp");   // duas buscas da mesma imagem não se misturam
        try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(data); }
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(f);
    }

    private static Bitmap decode(String url, int w, int h, boolean alpha) {
        try {
            File f = new File(dir, md5(url));
            BitmapFactory.Options o = f.exists() ? bounds(f) : null;
            if (o != null) {
                //noinspection ResultOfMethodCallIgnored
                f.setLastModified(System.currentTimeMillis());
            } else {   // não tem, ou ficou vazia porque a TV saiu da tomada: baixa de novo
                download(url, f);
                o = bounds(f);
                if (o == null) return null;
            }
            int s = 1;
            while (o.outWidth / (s * 2) >= w && o.outHeight / (s * 2) >= h) s *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = s;
            d.inPreferredConfig = alpha ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
            float fit = Math.max(w * (float) s / o.outWidth, h * (float) s / o.outHeight);
            if (fit < .9f) {   // guarda no tamanho em que aparece: gasta até 3 vezes menos memória
                d.inDensity = 10_000;
                d.inTargetDensity = Math.max(1, Math.round(10_000 * fit));
            }
            Bitmap b = BitmapFactory.decodeFile(f.getPath(), d);
            if (b != null) b.setDensity(Bitmap.DENSITY_NONE);
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    /** Tamanho da imagem guardada, ou null se o arquivo não abre. */
    private static BitmapFactory.Options bounds(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return o.outWidth > 0 && o.outHeight > 0 ? o : null;
    }

    private static void trimDisk() {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) total += f.length();
        if (total <= DISK_LIMIT) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        for (File f : files) {
            if (total <= DISK_LIMIT * 3 / 4) break;
            total -= f.length();
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    private static String md5(String s) throws Exception {
        byte[] d = MessageDigest.getInstance("MD5").digest(s.getBytes("UTF-8"));
        return String.format("%032x", new BigInteger(1, d));
    }
}
