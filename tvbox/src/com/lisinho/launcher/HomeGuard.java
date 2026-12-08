package com.lisinho.launcher;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Para aparelhos que não deixam trocar a tela inicial (Fire TV): quando a tela
 * inicial do fabricante aparece, abre o Lisinho no lugar dela.
 * - troca de janela para a tela da Amazon  -> abre o Lisinho
 * - qualquer tecla do controle com a tela da Amazon na frente -> abre o Lisinho
 *   (cobre o caso em que ela já estava aberta, ex.: logo após ligar a TV)
 * O botão "Início Amazon" do Lisinho libera a tela original por 10 minutos
 * ou até você abrir outro app.
 * Configuração em res/xml/homeguard.xml.
 */
public class HomeGuard extends AccessibilityService {

    static final String TAG = "Lisinho";
    static final String[] STOCK_HOMES = {"com.amazon.tv.launcher"};
    static final long BYPASS_MS = 10 * 60_000L;

    private long lastJump;

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();

        if (isStockHome(pkg)) {
            if (!bypassed()) jump();
        } else if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && !pkg.equals(getPackageName()) && !pkg.equals("com.android.systemui")
                && !pkg.contains(".ime") && !pkg.equals("android")) {
            SharedPreferences sp = prefs();
            if (sp.getLong("bypassUntil", 0) != 0) sp.edit().putLong("bypassUntil", 0).apply();
        }
    }

    @Override protected boolean onKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN || bypassed()) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        CharSequence pkg = root.getPackageName();
        root.recycle();
        if (pkg != null && isStockHome(pkg.toString())) {
            Log.i(TAG, "tecla na tela da Amazon -> Lisinho");
            jump();
            return true;   // a tecla não chega na tela da Amazon
        }
        return false;
    }

    private void jump() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastJump < 400) return;   // evita pulos repetidos
        lastJump = now;
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    private SharedPreferences prefs() { return getSharedPreferences("lisinho", MODE_PRIVATE); }

    private boolean bypassed() {
        return SystemClock.elapsedRealtime() < prefs().getLong("bypassUntil", 0);
    }

    static boolean isStockHome(String pkg) {
        for (String h : STOCK_HOMES) if (h.equals(pkg)) return true;
        return false;
    }

    static void allowStockHome(Context c) {
        c.getSharedPreferences("lisinho", MODE_PRIVATE).edit()
                .putLong("bypassUntil", SystemClock.elapsedRealtime() + BYPASS_MS).commit();
    }

    @Override public void onInterrupt() { }
}
