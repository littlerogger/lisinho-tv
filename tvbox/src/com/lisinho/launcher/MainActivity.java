package com.lisinho.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Launcher leve para TV: sem wallpaper, sem widgets, tudo desenhado em código.
 * O layout é desenhado numa tela de referência de 1280 px de largura e escalado
 * para a resolução real (720p, 1080p, 4K...).
 */
public class MainActivity extends Activity {

    static final int BG_TOP = 0xFF0B0F17, BG_BOTTOM = 0xFF18202E;
    static final int TILE = 0xFF1C2433, TILE_FOCUS = 0xFF2A3850;
    static final int ACCENT = 0xFF4FC3F7, TEXT = 0xFFECEFF4, MUTED = 0xFF8A94A6;
    static final int COLS = 6, TILE_W = 172, TILE_H = 112, GAP = 9;
    static final String AMAZON_HOME = "com.amazon.tv.launcher";

    static final Set<String> SKIP = new HashSet<>();
    static {
        SKIP.add("com.android.tv.settings");
        SKIP.add("com.android.settings");
        SKIP.add("com.amazon.tv.settings.v2");
        SKIP.add(AMAZON_HOME);
    }

    static class App {
        String pkg, cls, label, category;
        Drawable img;
        boolean banner;
    }

    final Handler ui = new Handler(Looper.getMainLooper());
    final Locale ptBR = new Locale("pt", "BR");
    SharedPreferences prefs;
    List<App> apps = new ArrayList<>();
    volatile boolean dirty = true;
    String lastFocus;
    float u = 1f;   // escala: pixels reais por pixel de referência

    TextView clock, date, ram, hiddenBtn, freeBtn;
    GridLayout grid;
    ScrollView scroll;

    int px(float v) { return Math.round(v * u); }

    final Runnable tick = new Runnable() {
        @Override public void run() {
            Date now = new Date();
            clock.setText(new SimpleDateFormat("HH:mm", ptBR).format(now));
            String d = new SimpleDateFormat("EEEE, d 'de' MMMM", ptBR).format(now);
            date.setText(Character.toUpperCase(d.charAt(0)) + d.substring(1));
            ram.setText("RAM livre  " + freeMb() + " MB");
            ui.postDelayed(this, 10_000);
        }
    };

    final BroadcastReceiver pkgRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            dirty = true;
            if (hasWindowFocus()) reload();
        }
    };

    // ---------------------------------------------------------------- ciclo de vida

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        u = getResources().getDisplayMetrics().widthPixels / 1280f;
        prefs = getSharedPreferences("lisinho", MODE_PRIVATE);
        if (!prefs.getBoolean("init", false)) {
            Set<String> pin = new HashSet<>(), hid = new HashSet<>();
            Collections.addAll(pin, "com.meuiptv.app", "com.google.android.youtube.tv",
                    "com.amazon.firetv.youtube");
            Collections.addAll(hid, "com.thirdparty.superuser", "com.droidlogic.appinstall");
            prefs.edit().putStringSet("pinned", pin).putStringSet("hidden", hid)
                    .putBoolean("init", true).apply();
        }
        if (!prefs.getBoolean("init_v2", false)) {
            // atalhos internos do Fire OS que só poluem a tela (continuam em "Ocultos")
            Set<String> hid = set("hidden");
            Collections.addAll(hid, "com.amazon.tv.earlyaccess", "com.amazon.ftv.profilepicker",
                    "com.amazon.firetv.troubleshooting", "com.amazon.whasettings",
                    "com.amazon.ftv.screensaver", "com.amazon.ssm");
            prefs.edit().putStringSet("hidden", hid).putBoolean("init_v2", true).apply();
        }
        setContentView(buildUi());

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgRx, f);
    }

    @Override protected void onResume() {
        super.onResume();
        ui.removeCallbacks(tick);
        tick.run();
        if (dirty) reload(); else render();
    }

    @Override protected void onPause() {
        super.onPause();
        ui.removeCallbacks(tick);
    }

    @Override protected void onDestroy() {
        unregisterReceiver(pkgRx);
        super.onDestroy();
    }

    @Override public void onBackPressed() { /* tela inicial: não sai */ }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        scroll.smoothScrollTo(0, 0);
        View first = grid.getChildCount() > 0 ? grid.getChildAt(0) : null;
        if (first != null) first.requestFocus();
    }

    // ---------------------------------------------------------------- interface

    View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG_TOP, BG_BOTTOM}));
        getWindow().setBackgroundDrawable(null);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(56), px(34), px(56), 0);
        col.setClipChildren(false);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(head, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout timeBox = new LinearLayout(this);
        timeBox.setOrientation(LinearLayout.VERTICAL);
        clock = text(56, TEXT, true);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        date = text(18, MUTED, false);
        timeBox.addView(clock);
        timeBox.addView(date);
        head.addView(timeBox, new LinearLayout.LayoutParams(0, -2, 1));

        ram = text(15, MUTED, false);
        ram.setPadding(0, 0, px(18), 0);
        head.addView(ram);

        hiddenBtn = pill("Ocultos", v -> showHidden());
        head.addView(hiddenBtn);
        freeBtn = pill("Liberar memória", v -> freeMemory());
        head.addView(freeBtn);
        if (installed(AMAZON_HOME)) {
            head.addView(pill("Início Amazon", v -> {
                HomeGuard.allowStockHome(this);
                open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .setPackage(AMAZON_HOME));
            }));
        } else {
            head.addView(pill("Wi-Fi", v -> open(new Intent(Settings.ACTION_WIFI_SETTINGS))));
        }
        head.addView(pill("Configurações", v -> open(new Intent(Settings.ACTION_SETTINGS))));

        TextView title = text(15, MUTED, true);
        title.setText("APLICATIVOS");
        title.setLetterSpacing(0.12f);
        title.setPadding(px(4), px(26), 0, px(6));
        col.addView(title);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, px(6), 0, px(30));
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        col.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        grid = new GridLayout(this);
        grid.setColumnCount(COLS);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        grid.setPadding(px(6), px(8), px(6), px(8));
        scroll.addView(grid, new ScrollView.LayoutParams(-1, -2));
        return root;
    }

    boolean installed(String pkg) {
        try { getPackageManager().getApplicationInfo(pkg, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    TextView text(float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }

    TextView pill(String label, View.OnClickListener click) {
        final TextView t = text(15, TEXT, false);
        t.setText(label);
        t.setPadding(px(20), px(11), px(20), px(11));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(click);
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(40));
        bg.setColor(TILE);
        t.setBackground(bg);
        t.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? ACCENT : TILE);
            t.setTextColor(has ? 0xFF0B0F17 : TEXT);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = px(10);
        t.setLayoutParams(lp);
        t.setId(View.generateViewId());
        return t;
    }

    // ---------------------------------------------------------------- apps

    void reload() {
        dirty = false;
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Map<String, App> map = new LinkedHashMap<>();
            collect(pm, map, Intent.CATEGORY_LEANBACK_LAUNCHER, true);
            collect(pm, map, Intent.CATEGORY_LAUNCHER, false);
            final List<App> list = new ArrayList<>(map.values());
            ui.post(() -> { apps = list; render(); });
        }, "lisinho-load").start();
    }

    void collect(PackageManager pm, Map<String, App> map, String cat, boolean leanback) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String p = ri.activityInfo.packageName;
            if (p.equals(getPackageName()) || SKIP.contains(p) || map.containsKey(p)) continue;
            App a = new App();
            a.pkg = p;
            a.cls = ri.activityInfo.name;
            a.category = cat;
            a.label = String.valueOf(ri.loadLabel(pm));
            Drawable banner = ri.activityInfo.loadBanner(pm);
            if (banner == null) banner = ri.activityInfo.applicationInfo.loadBanner(pm);
            if (banner != null) { a.img = banner; a.banner = true; }
            else a.img = ri.loadIcon(pm);
            map.put(p, a);
        }
    }

    void render() {
        final Set<String> pinned = set("pinned"), hidden = set("hidden");
        List<App> visible = new ArrayList<>();
        for (App a : apps) if (!hidden.contains(a.pkg)) visible.add(a);
        Collections.sort(visible, (x, y) -> {
            boolean px = pinned.contains(x.pkg), py = pinned.contains(y.pkg);
            if (px != py) return px ? -1 : 1;
            int cx = prefs.getInt("c_" + x.pkg, 0), cy = prefs.getInt("c_" + y.pkg, 0);
            if (cx != cy) return cy - cx;
            return x.label.compareToIgnoreCase(y.label);
        });

        hiddenBtn.setVisibility(hidden.isEmpty() ? View.GONE : View.VISIBLE);
        hiddenBtn.setText("Ocultos (" + hidden.size() + ")");

        grid.removeAllViews();
        View focusMe = null;
        for (App a : visible) {
            View tile = tile(a, pinned.contains(a.pkg));
            tile.setTag(grid.getChildCount() < COLS); // 1ª fileira: "para cima" vai aos botões do topo
            grid.addView(tile);
            if (focusMe == null || a.pkg.equals(lastFocus)) focusMe = tile;
        }
        if (focusMe != null) {
            final View f = focusMe;
            f.post(f::requestFocus);
        }
    }

    View tile(final App a, boolean isPinned) {
        final FrameLayout t = new FrameLayout(this);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = px(TILE_W);
        lp.height = px(TILE_H);
        lp.setMargins(px(GAP), px(GAP), px(GAP), px(GAP));
        t.setLayoutParams(lp);
        t.setFocusable(true);
        t.setClickable(true);

        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(12));
        bg.setColor(TILE);
        t.setBackground(bg);
        t.setPadding(px(4), px(4), px(4), px(4));

        if (a.banner) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(a.img);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            t.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        } else {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(a.img);
            box.addView(iv, new LinearLayout.LayoutParams(px(54), px(54)));
            TextView l = text(14, TEXT, false);
            l.setText(a.label);
            l.setSingleLine(true);
            l.setEllipsize(TextUtils.TruncateAt.END);
            l.setGravity(Gravity.CENTER);
            l.setPadding(px(8), px(10), px(8), 0);
            box.addView(l, new LinearLayout.LayoutParams(-1, -2));
            t.addView(box, new FrameLayout.LayoutParams(-1, -1));
        }

        if (isPinned) {
            TextView star = text(13, ACCENT, true);
            star.setText("★");
            FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            sp.setMargins(0, px(6), px(9), 0);
            t.addView(star, sp);
        }

        t.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? TILE_FOCUS : TILE);
            bg.setStroke(has ? px(3) : 0, ACCENT);
            v.animate().scaleX(has ? 1.08f : 1f).scaleY(has ? 1.08f : 1f).setDuration(110).start();
            v.setTranslationZ(has ? px(6) : 0);
            if (has) lastFocus = a.pkg;
        });
        t.setOnClickListener(v -> launch(a));
        t.setOnLongClickListener(v -> { menu(a); return true; });
        t.setOnKeyListener((v, code, ev) -> {
            if (code == KeyEvent.KEYCODE_MENU && ev.getAction() == KeyEvent.ACTION_UP) {
                menu(a);
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_UP && Boolean.TRUE.equals(v.getTag())) {
                if (ev.getAction() == KeyEvent.ACTION_DOWN) {
                    scroll.smoothScrollTo(0, 0);
                    freeBtn.requestFocus();
                }
                return true;
            }
            return false;
        });
        return t;
    }

    void launch(App a) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(a.category)
                .setComponent(new ComponentName(a.pkg, a.cls))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        prefs.edit().putInt("c_" + a.pkg, prefs.getInt("c_" + a.pkg, 0) + 1).apply();
        open(i);
    }

    void open(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir", Toast.LENGTH_SHORT).show();
        }
    }

    void menu(final App a) {
        final boolean isPinned = set("pinned").contains(a.pkg);
        String[] opts = {
                isPinned ? "Desafixar do topo" : "Fixar no topo",
                "Ocultar da tela inicial",
                "Forçar parada / Info do app",
                "Desinstalar"
        };
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(a.label)
                .setItems(opts, (d, w) -> {
                    switch (w) {
                        case 0: toggle("pinned", a.pkg); render(); break;
                        case 1: toggle("hidden", a.pkg); lastFocus = null; render(); break;
                        case 2: open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + a.pkg))); break;
                        case 3: open(new Intent(Intent.ACTION_DELETE,
                                Uri.parse("package:" + a.pkg))); break;
                    }
                })
                .show();
    }

    void showHidden() {
        final Set<String> hidden = set("hidden");
        final List<App> list = new ArrayList<>();
        for (App a : apps) if (hidden.contains(a.pkg)) list.add(a);
        if (list.isEmpty()) return;
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = "Mostrar: " + list.get(i).label;
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Apps ocultos")
                .setItems(names, (d, w) -> { toggle("hidden", list.get(w).pkg); render(); })
                .show();
    }

    Set<String> set(String key) {
        return new HashSet<>(prefs.getStringSet(key, Collections.<String>emptySet()));
    }

    void toggle(String key, String pkg) {
        Set<String> s = set(key);
        if (!s.remove(pkg)) s.add(pkg);
        prefs.edit().putStringSet(key, s).apply();
    }

    // ---------------------------------------------------------------- memória

    long freeMb() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem / (1024 * 1024);
    }

    void freeMemory() {
        final long before = freeMb();
        final ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        for (ApplicationInfo ai : getPackageManager().getInstalledApplications(0)) {
            if (ai.packageName.equals(getPackageName())) continue;
            am.killBackgroundProcesses(ai.packageName);
        }
        System.gc();
        ui.postDelayed(() -> {
            long now = freeMb();
            long gained = Math.max(0, now - before);
            ram.setText("RAM livre  " + now + " MB");
            Toast.makeText(this, "Memória liberada: +" + gained + " MB  (livre: " + now + " MB)",
                    Toast.LENGTH_SHORT).show();
        }, 900);
    }
}
