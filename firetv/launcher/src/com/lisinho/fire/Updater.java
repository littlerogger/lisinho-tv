package com.lisinho.fire;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;

/**
 * Atualização pela última Release do GitHub (littlerogger/lisinho-tv).
 * O app procura sozinho (ao abrir e a cada 12 h); se a versão da Release for mais nova, oferece atualizar.
 * A instalação usa o instalador do próprio Android, que pede uma confirmação na tela (exigência do sistema
 * para apps instalados por fora da loja). Configurações e o serviço de tela inicial continuam depois.
 */
final class Updater {
    private Updater() { }

    static final String API = "https://api.github.com/repos/littlerogger/lisinho-tv/releases/latest";
    static final String ASSET = "LisinhoFire.apk";
    static final long INTERVAL = 12 * 3600_000L;

    static final class Release {
        String version, notes, apkUrl;
    }

    /** Busca a última Release; null se não tiver o APK do Fire TV. Rodar fora da thread da tela. */
    static Release latest() throws Exception {
        JSONObject j = new JSONObject(Net.text(API, null));
        Release r = new Release();
        r.version = j.optString("tag_name").replaceFirst("^[vV]", "");
        r.notes = j.optString("body", "");
        JSONArray assets = j.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (ASSET.equals(a.optString("name"))) r.apkUrl = a.optString("browser_download_url");
            }
        }
        return r.apkUrl == null || r.version.isEmpty() ? null : r;
    }

    static String current(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    /** >0 se a for mais nova que b ("1.2.0" > "1.1.1"). */
    static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    private static int num(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9].*$", "")); } catch (Exception e) { return 0; }
    }

    /** Baixa o APK e entrega ao instalador do Android. Rodar fora da thread da tela. */
    static void install(Context c, Release r) throws Exception {
        byte[] apk = Net.bytes(r.apkUrl, null);
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        int id = pi.createSession(params);
        PackageInstaller.Session s = pi.openSession(id);
        try (OutputStream o = s.openWrite("lisinho", 0, apk.length)) {
            o.write(apk);
            s.fsync(o);
        }
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;   // o sistema preenche o resultado
        PendingIntent done = PendingIntent.getBroadcast(c, id, new Intent(c, Result.class), flags);
        s.commit(done.getIntentSender());
        s.close();
    }

    /** Resultado do instalador: abre a tela de confirmação ou avisa se falhou. */
    public static final class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (status != PackageInstaller.STATUS_SUCCESS) {
                String msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Toast.makeText(c, "Não deu para atualizar" + (msg != null ? ": " + msg : "")
                        + ". Confira em Opções do desenvolvedor › Apps de fontes desconhecidas.", Toast.LENGTH_LONG).show();
            }
        }
    }
}
