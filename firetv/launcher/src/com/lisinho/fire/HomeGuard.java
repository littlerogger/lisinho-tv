package com.lisinho.fire;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * O Fire OS não deixa trocar a tela inicial. Este serviço de acessibilidade
 * abre o Lisinho Fire sempre que a tela inicial da Amazon fica na frente:
 *  - na hora em que ela abre (evento de troca de janela);
 *  - e por uma checagem leve a cada 1,5 s, que cobre os casos em que ela já
 *    estava aberta (logo após ligar, ao voltar de um app, fim da liberação).
 * O Fire OS não repassa as teclas do controle para a acessibilidade, por isso a checagem.
 * O botão "Tela da Amazon" libera a tela original por 5 minutos ou até abrir outro app.
 */
public class HomeGuard extends AccessibilityService {

    static final String AMAZON_HOME = "com.amazon.tv.launcher";
    static final long BYPASS_MS = 5 * 60_000L;
    static final long POLL_MS = 1500;

    private final Handler h = new Handler(Looper.getMainLooper());
    private long lastJump;
    private PowerManager pm;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            try {
                if (pm.isInteractive() && !bypassed()) {
                    AccessibilityNodeInfo root = getRootInActiveWindow();
                    if (root != null) {
                        CharSequence pkg = root.getPackageName();
                        if (pkg != null && AMAZON_HOME.contentEquals(pkg)) jump();
                    }
                }
            } catch (Exception ignored) { }
            h.postDelayed(this, POLL_MS);
        }
    };

    @Override protected void onServiceConnected() {
        pm = (PowerManager) getSystemService(POWER_SERVICE);
        h.removeCallbacks(poll);
        h.postDelayed(poll, POLL_MS);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (AMAZON_HOME.equals(pkg)) {
            if (!bypassed()) jump();
        } else if (!pkg.equals(getPackageName()) && !pkg.equals("com.android.systemui")
                && !pkg.contains(".ime") && !pkg.equals("android")) {
            SharedPreferences sp = prefs();
            if (sp.getLong("bypassUntil", 0) != 0) sp.edit().putLong("bypassUntil", 0).apply();
        }
    }

    private void jump() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastJump < 1000) return;
        lastJump = now;
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    private SharedPreferences prefs() { return getSharedPreferences("fire", MODE_PRIVATE); }

    private boolean bypassed() {
        return SystemClock.elapsedRealtime() < prefs().getLong("bypassUntil", 0);
    }

    static void allowAmazonHome(Context c) {
        c.getSharedPreferences("fire", MODE_PRIVATE).edit()
                .putLong("bypassUntil", SystemClock.elapsedRealtime() + BYPASS_MS).commit();
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        h.removeCallbacks(poll);
        super.onDestroy();
    }
}
