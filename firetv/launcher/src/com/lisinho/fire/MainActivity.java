package com.lisinho.fire;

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
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lisinho Fire: tela inicial para o Fire TV com clima, filmes e séries em alta (TMDB),
 * futebol (ESPN), notícias (g1) e seus apps. Desenhada numa tela de referência de
 * 1280 px de largura e escalada para a resolução real.
 */
public class MainActivity extends Activity {

    // ------------------------------------------------------------ visual
    static final int BG_TOP = 0xFF0B0F17, BG_BOTTOM = 0xFF151C29;
    static final int TILE = 0xFF1C2433, TILE_FOCUS = 0xFF2A3850;
    static final int ACCENT = 0xFF4FC3F7, TEXT = 0xFFECEFF4, MUTED = 0xFF8A94A6, LIVE = 0xFFFF5252;

    // ------------------------------------------------------------ tempos de atualização
    static final long WEATHER_TTL = 30 * 60_000L, NEWS_TTL = 20 * 60_000L, TMDB_TTL = 6 * 3600_000L;
    static final long FOOT_TTL_IDLE = 15 * 60_000L, FOOT_TTL_LIVE = 2 * 60_000L;

    static final Set<String> SKIP = new HashSet<>();
    static {
        Collections.addAll(SKIP, "com.amazon.tv.launcher", "com.amazon.tv.settings.v2",
                "com.android.settings", "com.lisinho.launcher");
    }

    static class App {
        String pkg, cls, label, category;
        Drawable img;
        boolean banner, system;
    }

    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newFixedThreadPool(2);
    final Locale ptBR = new Locale("pt", "BR");
    final Set<String> inflight = Collections.synchronizedSet(new HashSet<>());
    final Map<String, List<Data.Provider>> providerCache = Collections.synchronizedMap(new HashMap<>());

    SharedPreferences prefs;
    Net.Store store;
    float u = 1f;

    // dados
    List<App> apps = new ArrayList<>();
    List<Data.Title> trending = new ArrayList<>(), cinema = new ArrayList<>();
    List<Data.Match> matches = new ArrayList<>();
    List<String> news = new ArrayList<>();
    int heroIndex = -1, newsIndex = -1;
    volatile boolean appsDirty = true;
    String lastFocusKey;

    // views
    FrameLayout heroLayer;
    ImageView backdrop;
    ScrollView scroll;
    LinearLayout content, weatherBox, weatherDays, newsBar;
    TextView clock, date, wTemp, wCity, wInfo, ram, freeBtn, guardBtn;
    ImageView wIcon;
    TextView heroTag, heroTitle, heroMeta, heroOverview, heroWhere, newsText;
    LinearLayout heroNav;   // o próprio destaque: recebe o foco sem mostrar nada
    Data.Title heroCurrent;
    Row favRow, trendRow, cinemaRow, footRow, nbaRow;
    List<Data.Match> nba = new ArrayList<>();
    TextView allTitle;
    GridLayout allGrid;

    int px(float v) { return Math.round(v * u); }

    // ================================================================ ciclo de vida

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        u = getResources().getDisplayMetrics().widthPixels / 1280f;
        prefs = getSharedPreferences("fire", MODE_PRIVATE);
        store = new Net.Store(getFilesDir());
        Img.init(this);
        firstRunDefaults();
        setContentView(buildUi());

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgRx, f);

        loadCached();
    }

    @Override protected void onResume() {
        super.onResume();
        ui.removeCallbacks(tick);
        ui.post(tick);
        ui.removeCallbacks(rotateHero);
        ui.postDelayed(rotateHero, 12_000);
        ui.removeCallbacks(rotateNews);
        ui.postDelayed(rotateNews, 8_000);
        if (appsDirty) reloadApps(); else renderApps();
        refresh(false);
        updateGuardPill();
        ui.removeCallbacks(askGuard);
        ui.postDelayed(askGuard, 2500);
    }

    @Override protected void onPause() {
        super.onPause();
        ui.removeCallbacks(tick);
        ui.removeCallbacks(rotateHero);
        ui.removeCallbacks(rotateNews);
        ui.removeCallbacks(askGuard);
    }

    @Override protected void onDestroy() {
        unregisterReceiver(pkgRx);
        io.shutdownNow();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (detailOpen()) closeDetail();   // tela inicial: fora isso, não sai
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (detailOpen()) {
            detail.setVisibility(View.GONE);
            dCurrent = null;
            content.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        }
        scroll.smoothScrollTo(0, 0);
        if (favRow.items.getChildCount() > 0) favRow.items.getChildAt(0).requestFocus();
    }

    final BroadcastReceiver pkgRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            appsDirty = true;
            if (hasWindowFocus()) reloadApps();
        }
    };

    void firstRunDefaults() {
        if (prefs.getBoolean("init", false) && !prefs.getBoolean("fix_whasettings", false)) {
            // corrige um teste que tirou "Configurações da Amazon" dos ocultos sem querer
            Set<String> hid = set("hidden");
            hid.add("com.amazon.whasettings");
            prefs.edit().putStringSet("hidden", hid).putBoolean("fix_whasettings", true).apply();
        }
        if (prefs.getBoolean("init", false)) return;
        Set<String> pin = new HashSet<>(), hid = new HashSet<>();
        Collections.addAll(pin, "com.meuiptv.app", "com.amazon.firetv.youtube", "com.amazon.firebat",
                "com.globo.globotv");
        Collections.addAll(hid, "com.amazon.tv.earlyaccess", "com.amazon.ftv.profilepicker",
                "com.amazon.firetv.troubleshooting", "com.amazon.whasettings", "com.amazon.ftv.screensaver",
                "com.amazon.ssm");
        prefs.edit().putStringSet("pinned", pin).putStringSet("hidden", hid)
                .putBoolean("show_weather", true).putBoolean("show_movies", true)
                .putBoolean("show_football", true).putBoolean("show_news", true)
                .putBoolean("init", true).apply();
    }

    // ================================================================ temporizadores

    final Runnable tick = new Runnable() {
        @Override public void run() {
            Date now = new Date();
            clock.setText(new SimpleDateFormat("HH:mm", ptBR).format(now));
            String d = new SimpleDateFormat("EEEE, d 'de' MMMM", ptBR).format(now);
            date.setText(Character.toUpperCase(d.charAt(0)) + d.substring(1));
            ram.setText("RAM livre " + freeMb() + " MB");
            refresh(false);   // só busca o que estiver vencido
            if (System.currentTimeMillis() - prefs.getLong("upd_check", 0) > Updater.INTERVAL) checkUpdate(false);
            ui.postDelayed(this, 30_000);
        }
    };

    final Runnable rotateHero = new Runnable() {
        @Override public void run() {
            // não troca sozinho enquanto a pessoa está no controle do destaque (lendo)
            if (scroll.getScrollY() < px(200) && (heroNav == null || !heroNav.hasFocus())) showHero(heroIndex + 1);
            ui.postDelayed(this, 12_000);
        }
    };

    final Runnable rotateNews = new Runnable() {
        @Override public void run() {
            showNews(newsIndex + 1);
            ui.postDelayed(this, 8_000);
        }
    };

    // ================================================================ interface

    View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG_TOP, BG_BOTTOM}));
        getWindow().setBackgroundDrawable(null);

        // camada do destaque (imagem de fundo do filme)
        heroLayer = new FrameLayout(this);
        backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroLayer.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        View shadeL = new View(this);
        shadeL.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF50B0F17, 0xC00B0F17, 0x300B0F17}));
        heroLayer.addView(shadeL, new FrameLayout.LayoutParams(-1, -1));
        View shadeB = new View(this);
        shadeB.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x000B0F17, 0x000B0F17, BG_TOP}));
        heroLayer.addView(shadeB, new FrameLayout.LayoutParams(-1, -1));
        root.addView(heroLayer, new FrameLayout.LayoutParams(-1, px(500)));

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipChildren(false);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) ->
                heroLayer.setAlpha(Math.max(0f, 1f - y / (float) px(360))));
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(px(56), px(28), px(56), px(90));
        content.setClipChildren(false);
        content.setClipToPadding(false);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        content.addView(buildHeader());
        content.addView(buildHero());

        favRow = row("Seus apps");
        trendRow = row("Em alta na semana");
        cinemaRow = row("Nos cinemas");
        footRow = row("Futebol");
        nbaRow = row("NBA");
        allTitle = sectionTitle("Todos os apps");
        content.addView(allTitle);
        allGrid = new GridLayout(this);
        allGrid.setColumnCount(6);
        allGrid.setClipChildren(false);
        allGrid.setClipToPadding(false);
        content.addView(allGrid, new LinearLayout.LayoutParams(-1, -2));

        // botões de manutenção/configuração ficam no fim da lista, longe do caminho
        content.addView(sectionTitle("Opções"));
        content.addView(buildPills());

        root.addView(buildNewsBar(), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.addView(buildDetail(), new FrameLayout.LayoutParams(-1, -1));
        root.getViewTreeObserver().addOnGlobalFocusChangeListener((old, now) -> {
            if (now != null && isDescendant(now, content)) scrollToFocus(now);
        });
        return root;
    }

    /** Rolagem estilo TV: "Seus apps" mostra o topo; as outras fileiras sobem para perto do topo. */
    void scrollToFocus(View v) {
        if (v.getParent() == freeBtn.getParent()) {   // botões do fim: rola até o final
            scroll.smoothScrollTo(0, content.getHeight());
            return;
        }
        if (isDescendant(v, favRow.items) || v == heroNav) {
            scroll.smoothScrollTo(0, 0);
            return;
        }
        android.graphics.Rect r = new android.graphics.Rect();
        v.getDrawingRect(r);
        content.offsetDescendantRectToMyCoords(v, r);
        scroll.smoothScrollTo(0, Math.max(0, r.top - px(110)));
    }

    boolean wantInitialFocus = true;

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has && wantInitialFocus) ui.postDelayed(this::initialFocus, 250);
    }

    /** Ao abrir, o foco vai para o primeiro app (e não para o primeiro botão, que o sistema escolheria). */
    void initialFocus() {
        if (!wantInitialFocus || favRow.items.getChildCount() == 0) return;
        wantInitialFocus = false;
        focusedOnce = true;
        favRow.items.getChildAt(0).requestFocus();
    }

    /** Chave do item em foco, para devolver o foco depois de redesenhar uma fileira. */
    String focusedKey(ViewGroup within) {
        View f = getCurrentFocus();
        if (f == null || !isDescendant(f, within)) return null;
        Object k = f.getTag(R_KEY);
        return k == null ? "" : k.toString();
    }

    void refocus(String key, ViewGroup within) {
        if (key == null) return;
        View v = findByKey(within, key);
        if (v == null && within.getChildCount() > 0) v = within.getChildAt(0);
        if (v != null) v.requestFocus();
    }

    View buildHeader() {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout timeBox = new LinearLayout(this);
        timeBox.setOrientation(LinearLayout.VERTICAL);
        clock = text(52, TEXT, false);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        date = text(17, MUTED, false);
        date.setPadding(0, px(4), 0, 0);
        timeBox.addView(clock);
        timeBox.addView(date);
        head.addView(timeBox, new LinearLayout.LayoutParams(0, -2, 1));

        weatherBox = new LinearLayout(this);
        weatherBox.setOrientation(LinearLayout.HORIZONTAL);
        weatherBox.setGravity(Gravity.CENTER_VERTICAL);
        weatherBox.setPadding(px(18), px(12), px(18), px(12));
        GradientDrawable wbg = new GradientDrawable();
        wbg.setColor(0x99141B28);
        wbg.setCornerRadius(px(16));
        weatherBox.setBackground(wbg);

        wIcon = new ImageView(this);   // desenho do clima (igual na LG e na Samsung)
        weatherBox.addView(wIcon, new LinearLayout.LayoutParams(px(54), px(54)));
        LinearLayout wCol = new LinearLayout(this);
        wCol.setOrientation(LinearLayout.VERTICAL);
        wCol.setPadding(px(10), 0, px(16), 0);
        wTemp = text(32, TEXT, true);
        wCity = text(14, MUTED, false);
        wInfo = text(13, MUTED, false);
        wCol.addView(wTemp);
        wCol.addView(wCity);
        wCol.addView(wInfo);
        weatherBox.addView(wCol);
        weatherDays = new LinearLayout(this);
        weatherDays.setOrientation(LinearLayout.HORIZONTAL);
        weatherBox.addView(weatherDays);
        weatherBox.setVisibility(View.GONE);
        head.addView(weatherBox);
        return head;
    }

    View buildHero() {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(0, px(34), 0, 0);
        heroTag = text(13, ACCENT, true);
        heroTag.setLetterSpacing(0.14f);
        heroTitle = text(36, TEXT, true);
        heroTitle.setMaxLines(2);
        heroTitle.setEllipsize(TextUtils.TruncateAt.END);
        heroTitle.setPadding(0, px(8), 0, px(6));
        heroMeta = text(15, MUTED, false);
        heroOverview = text(16, 0xFFD5DAE3, false);
        heroOverview.setMaxLines(3);
        heroOverview.setEllipsize(TextUtils.TruncateAt.END);
        heroOverview.setLineSpacing(px(4), 1f);
        heroOverview.setPadding(0, px(12), 0, px(10));
        heroWhere = text(15, ACCENT, false);
        hero.addView(heroTag);
        hero.addView(heroTitle, new LinearLayout.LayoutParams(px(720), -2));
        hero.addView(heroMeta);
        hero.addView(heroOverview, new LinearLayout.LayoutParams(px(640), -2));
        hero.addView(heroWhere);
        // O destaque inteiro recebe o foco (subindo de "Seus apps"), sem nada aparecer:
        // ◀ ▶ trocam o filme, OK abre os detalhes.
        heroNav = hero;
        hero.setFocusable(true);
        hero.setClickable(true);
        if (android.os.Build.VERSION.SDK_INT >= 26) hero.setDefaultFocusHighlightEnabled(false);   // sem realce
        hero.setOnClickListener(v -> { if (heroCurrent != null) showTitle(heroCurrent, false); });
        hero.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN || heroIndex < 0) return false;
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                showHero(heroIndex + (code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1));
                ui.removeCallbacks(rotateHero);
                ui.postDelayed(rotateHero, 20_000);
                return true;
            }
            return false;
        });
        hero.setMinimumHeight(px(236));
        return hero;
    }

    View buildPills() {
        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pills.setGravity(Gravity.CENTER_VERTICAL);
        pills.setPadding(0, px(4), 0, px(10));
        guardBtn = pill("Ativar como tela inicial", v -> showGuardHelp());
        pills.addView(guardBtn);
        freeBtn = pill("Liberar memória", v -> freeMemory());
        pills.addView(freeBtn);
        pills.addView(pill("Tela da Amazon", v -> {
            HomeGuard.allowAmazonHome(this);
            open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .setPackage(HomeGuard.AMAZON_HOME));
        }));
        pills.addView(pill("Ajustes", v -> showSettings()));
        pills.addView(pill("Configurações", v -> open(new Intent(Settings.ACTION_SETTINGS))));
        pills.addView(pill("Apps ocultos", v -> showHidden()));
        pills.addView(pill("Procurar atualização", v -> checkUpdate(true)));
        View spacer = new View(this);
        pills.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        ram = text(14, MUTED, false);
        pills.addView(ram);
        return pills;
    }

    View buildNewsBar() {
        newsBar = new LinearLayout(this);
        newsBar.setOrientation(LinearLayout.HORIZONTAL);
        newsBar.setGravity(Gravity.CENTER_VERTICAL);
        newsBar.setPadding(px(56), px(12), px(56), px(14));
        newsBar.setBackgroundColor(0xF50B0F17);
        newsBar.setElevation(px(8));
        TextView tag = text(12, 0xFF0B0F17, true);
        tag.setText("g1");
        tag.setPadding(px(8), px(3), px(8), px(3));
        GradientDrawable tb = new GradientDrawable();
        tb.setColor(0xFFC4170C);
        tb.setCornerRadius(px(6));
        tag.setBackground(tb);
        tag.setTextColor(0xFFFFFFFF);
        newsBar.addView(tag);
        newsText = text(16, TEXT, false);
        newsText.setSingleLine(true);
        newsText.setEllipsize(TextUtils.TruncateAt.END);
        newsText.setPadding(px(12), 0, 0, 0);
        newsBar.addView(newsText, new LinearLayout.LayoutParams(0, -2, 1));
        newsBar.setVisibility(View.GONE);
        return newsBar;
    }

    // ------------------------------------------------------------ peças reutilizáveis

    static final class Row {
        TextView title;
        HorizontalScrollView hs;
        LinearLayout items;

        void show(boolean v) {
            int vis = v ? View.VISIBLE : View.GONE;
            title.setVisibility(vis);
            hs.setVisibility(vis);
        }
    }

    TextView sectionTitle(String s) {
        TextView t = text(18, TEXT, true);
        t.setText(s);
        t.setPadding(px(2), px(26), 0, px(8));
        return t;
    }

    Row row(String title) {
        Row r = new Row();
        r.title = sectionTitle(title);
        content.addView(r.title);
        r.hs = new HorizontalScrollView(this);
        r.hs.setHorizontalScrollBarEnabled(false);
        r.hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        r.hs.setClipChildren(false);
        r.hs.setClipToPadding(false);
        r.hs.setPadding(px(4), px(8), px(4), px(10));
        r.items = new LinearLayout(this);
        r.items.setOrientation(LinearLayout.HORIZONTAL);
        r.items.setClipChildren(false);
        r.hs.addView(r.items);
        content.addView(r.hs, new LinearLayout.LayoutParams(-1, -2));
        r.show(false);
        return r;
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
        t.setPadding(px(18), px(10), px(18), px(10));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(click);
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(40));
        bg.setColor(0xCC1C2433);
        t.setBackground(bg);
        t.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? ACCENT : 0xCC1C2433);
            t.setTextColor(has ? 0xFF0B0F17 : TEXT);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = px(10);
        t.setLayoutParams(lp);
        return t;
    }

    GradientDrawable cardBg() {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(12));
        bg.setColor(TILE);
        return bg;
    }

    /** Efeito de foco: cresce, borda azul, fica por cima. */
    void focusFx(View v, GradientDrawable bg, String key) {
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener((x, has) -> {
            bg.setColor(has ? TILE_FOCUS : TILE);
            bg.setStroke(has ? px(3) : 0, ACCENT);
            x.animate().scaleX(has ? 1.07f : 1f).scaleY(has ? 1.07f : 1f).setDuration(110).start();
            x.setTranslationZ(has ? px(6) : 0);
            if (has) lastFocusKey = key;
        });
    }

    LinearLayout.LayoutParams rowLp(int w, int h) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(w), px(h));
        lp.rightMargin = px(16);
        return lp;
    }

    // ================================================================ navegação pelo controle

    /** Cima/baixo por geometria em toda a tela (o ScrollView padrão às vezes engole a tecla). */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if ((k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN)
                && e.getAction() == KeyEvent.ACTION_DOWN) {
            View cur = getCurrentFocus();
            if (cur != null && isDescendant(cur, content)) {
                int dir = k == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP : View.FOCUS_DOWN;
                View next = FocusFinder.getInstance().findNextFocus(content, cur, dir);
                if (next != null) next.requestFocus(dir);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    static boolean isDescendant(View v, ViewGroup parent) {
        for (android.view.ViewParent p = v.getParent(); p != null; p = p.getParent()) {
            if (p == parent) return true;
        }
        return false;
    }

    // ================================================================ apps

    void reloadApps() {
        appsDirty = false;
        io.execute(() -> {
            PackageManager pm = getPackageManager();
            Map<String, App> map = new LinkedHashMap<>();
            collect(pm, map, Intent.CATEGORY_LEANBACK_LAUNCHER);
            collect(pm, map, Intent.CATEGORY_LAUNCHER);
            final List<App> list = new ArrayList<>(map.values());
            Collections.sort(list, (x, y) -> x.label.compareToIgnoreCase(y.label));
            ui.post(() -> { apps = list; renderApps(); });
        });
    }

    void collect(PackageManager pm, Map<String, App> map, String cat) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String p = ri.activityInfo.packageName;
            if (p.equals(getPackageName()) || SKIP.contains(p) || map.containsKey(p)) continue;
            App a = new App();
            a.pkg = p;
            a.cls = ri.activityInfo.name;
            a.category = cat;
            a.label = String.valueOf(ri.loadLabel(pm));
            a.system = (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            Drawable banner = ri.activityInfo.loadBanner(pm);
            if (banner == null) banner = ri.activityInfo.applicationInfo.loadBanner(pm);
            if (banner != null) { a.img = banner; a.banner = true; }
            else a.img = ri.loadIcon(pm);
            map.put(p, a);
        }
    }

    void renderApps() {
        final Set<String> pinned = set("pinned"), hidden = set("hidden");
        List<App> visible = new ArrayList<>();
        for (App a : apps) if (!hidden.contains(a.pkg)) visible.add(a);

        // "Seus apps": fixados, depois os mais usados; se faltar, completa com apps que você instalou
        List<App> favs = new ArrayList<>();
        for (App a : visible) if (pinned.contains(a.pkg) || prefs.getInt("c_" + a.pkg, 0) > 0) favs.add(a);
        Collections.sort(favs, (x, y) -> {
            boolean px = pinned.contains(x.pkg), py = pinned.contains(y.pkg);
            if (px != py) return px ? -1 : 1;
            return prefs.getInt("c_" + y.pkg, 0) - prefs.getInt("c_" + x.pkg, 0);
        });
        for (App a : visible) {
            if (favs.size() >= 8) break;
            if (!a.system && !favs.contains(a)) favs.add(a);
        }
        String keepFav = focusedKey(favRow.items), keepAll = focusedKey(allGrid);
        favRow.items.removeAllViews();
        for (int i = 0; i < Math.min(10, favs.size()); i++) {
            App a = favs.get(i);
            favRow.items.addView(appCard(a, 200, 112, pinned.contains(a.pkg)), rowLp(200, 112));
        }
        favRow.show(!favs.isEmpty());

        allGrid.removeAllViews();
        for (App a : visible) {
            View t = appCard(a, 172, 100, pinned.contains(a.pkg));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = px(172);
            lp.height = px(100);
            lp.setMargins(0, px(6), px(17), px(12));
            allGrid.addView(t, lp);
        }
        refocus(keepFav, favRow.items);
        refocus(keepAll, allGrid);
        restoreFocus();
    }

    boolean focusedOnce;

    void restoreFocus() {
        if (wantInitialFocus) { ui.postDelayed(this::initialFocus, 250); return; }
        View cur = getCurrentFocus();
        if (focusedOnce && cur != null && isDescendant(cur, content)) return;
        View target = findByKey(content, lastFocusKey);
        if (target == null && favRow.items.getChildCount() > 0) target = favRow.items.getChildAt(0);
        if (target != null) {
            focusedOnce = true;
            final View t = target;
            t.post(t::requestFocus);
        }
    }

    View findByKey(ViewGroup g, String key) {
        if (key == null) return null;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (key.equals(c.getTag(R_KEY))) return c;
            if (c instanceof ViewGroup) {
                View f = findByKey((ViewGroup) c, key);
                if (f != null) return f;
            }
        }
        return null;
    }

    static final int R_KEY = 0x7f0f0001;

    View appCard(final App a, int w, int h, boolean isPinned) {
        final FrameLayout t = new FrameLayout(this);
        GradientDrawable bg = cardBg();
        t.setBackground(bg);
        t.setPadding(px(4), px(4), px(4), px(4));
        String key = "app:" + a.pkg + ":" + w;
        t.setTag(R_KEY, key);
        focusFx(t, bg, key);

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
            box.addView(iv, new LinearLayout.LayoutParams(px(h * 0.46f), px(h * 0.46f)));
            TextView l = text(14, TEXT, false);
            l.setText(a.label);
            l.setSingleLine(true);
            l.setEllipsize(TextUtils.TruncateAt.END);
            l.setGravity(Gravity.CENTER);
            l.setPadding(px(8), px(8), px(8), 0);
            box.addView(l, new LinearLayout.LayoutParams(-1, -2));
            t.addView(box, new FrameLayout.LayoutParams(-1, -1));
        }
        if (isPinned) {
            TextView star = text(13, ACCENT, true);
            star.setText("★");
            FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            sp.setMargins(0, px(5), px(8), 0);
            t.addView(star, sp);
        }
        t.setOnClickListener(v -> launch(a));
        t.setOnLongClickListener(v -> { appMenu(a); return true; });
        t.setOnKeyListener((v, code, ev) -> {
            if (code == KeyEvent.KEYCODE_MENU && ev.getAction() == KeyEvent.ACTION_UP) { appMenu(a); return true; }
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

    void appMenu(final App a) {
        final boolean isPinned = set("pinned").contains(a.pkg);
        String[] opts = {
                isPinned ? "Tirar de \"Seus apps\"" : "Fixar em \"Seus apps\"",
                "Ocultar da tela inicial",
                "Informações do app",
                "Desinstalar"
        };
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(a.label)
                .setItems(opts, (d, w) -> {
                    switch (w) {
                        case 0: toggle("pinned", a.pkg); renderApps(); break;
                        case 1: toggle("hidden", a.pkg); lastFocusKey = null; renderApps(); break;
                        case 2: open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + a.pkg))); break;
                        case 3: open(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg))); break;
                    }
                })
                .show();
    }

    void showHidden() {
        final Set<String> hidden = set("hidden");
        final List<App> list = new ArrayList<>();
        for (App a : apps) if (hidden.contains(a.pkg)) list.add(a);
        if (list.isEmpty()) {
            Toast.makeText(this, "Nenhum app oculto", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = "Mostrar: " + list.get(i).label;
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Apps ocultos")
                .setItems(names, (d, w) -> { toggle("hidden", list.get(w).pkg); renderApps(); })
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

    // ================================================================ dados: cache + atualização

    String tmdbKey() { return prefs.getString("tmdb_key", "").trim(); }

    boolean on(String what) { return prefs.getBoolean("show_" + what, true); }

    /** Mostra na hora o que já está salvo no aparelho; depois atualiza pela internet. */
    void loadCached() {
        io.execute(() -> {
            try { String s = store.read("weather"); if (s != null) { Data.Weather w = Data.parseWeather(s); ui.post(() -> showWeather(w)); } } catch (Exception ignored) { }
            try { String s = store.read("news"); if (s != null) { List<String> n = Data.parseNews(s); ui.post(() -> { news = n; showNews(0); }); } } catch (Exception ignored) { }
            try { String s = store.read("football"); if (s != null) { List<Data.Match> m = Data.parseFootball(s); ui.post(() -> { matches = m; renderFootball(); }); } } catch (Exception ignored) { }
            try { String s = store.read("nba"); if (s != null) { List<Data.Match> m = Data.parseNba(s); ui.post(() -> { nba = m; renderNba(); }); } } catch (Exception ignored) { }
            {
                try { String s = store.read("trending"); if (s != null) { List<Data.Title> t = Data.parseTitles(s, "movie"); ui.post(() -> { trending = t; renderMovies(); }); } } catch (Exception ignored) { }
                try { String s = store.read("cinema"); if (s != null) { List<Data.Title> t = Data.parseTitles(s, "movie"); ui.post(() -> { cinema = t; renderMovies(); }); } } catch (Exception ignored) { }
            }
            ui.post(this::applyVisibility);
        });
    }

    void refresh(boolean force) {
        if (on("weather") && (force || store.age("weather") > WEATHER_TTL)) {
            job("weather", () -> {
                Data.Weather w = Data.parseWeather(Data.fetchWeather(store, prefs.getString("city", "")));
                ui.post(() -> showWeather(w));
            });
        }
        if (on("news") && (force || store.age("news") > NEWS_TTL)) {
            job("news", () -> {
                List<String> n = Data.parseNews(Data.fetchNews(store));
                ui.post(() -> { news = n; showNews(0); });
            });
        }
        long footTtl = Data.anyLiveOrSoon(matches) ? FOOT_TTL_LIVE : FOOT_TTL_IDLE;
        if (on("football") && (force || store.age("football") > footTtl)) {
            job("football", () -> {
                List<Data.Match> m = Data.parseFootball(Data.fetchFootball(store));
                ui.post(() -> { matches = m; renderFootball(); });
            });
        }
        long nbaTtl = Data.anyLiveOrSoon(nba) ? FOOT_TTL_LIVE : FOOT_TTL_IDLE;
        if (on("nba") && (force || store.age("nba") > nbaTtl)) {
            job("nba", () -> {
                List<Data.Match> m = Data.parseNba(Data.fetchNba(store));
                ui.post(() -> { nba = m; renderNba(); });
            });
        }
        final String key = tmdbKey();
        if (on("movies")) {
            if (force || store.age("trending") > TMDB_TTL) job("trending", () -> {
                List<Data.Title> t = Data.parseTitles(Data.fetchTrending(store, key), "movie");
                ui.post(() -> { trending = t; renderMovies(); });
            });
            if (force || store.age("cinema") > TMDB_TTL) job("cinema", () -> {
                List<Data.Title> t = Data.parseTitles(Data.fetchCinema(store, key), "movie");
                ui.post(() -> { cinema = t; renderMovies(); });
            });
        }
    }

    interface Job { void run() throws Exception; }

    /** Executa uma busca em segundo plano, sem duplicar a mesma busca. */
    void job(final String name, final Job j) {
        if (!inflight.add(name)) return;
        io.execute(() -> {
            try { j.run(); }
            catch (Exception e) {
                if (name.equals("trending") && !tmdbKey().isEmpty()) ui.post(() -> Toast.makeText(this,
                        "TMDB recusou a chave. Confira em Ajustes.", Toast.LENGTH_LONG).show());
            }
            finally { inflight.remove(name); }
        });
    }

    void applyVisibility() {
        weatherBox.setVisibility(on("weather") && wTemp.length() > 0 ? View.VISIBLE : View.GONE);
        newsBar.setVisibility(on("news") && !news.isEmpty() ? View.VISIBLE : View.GONE);
        renderFootball();
        renderNba();
        renderMovies();
    }

    // ================================================================ blocos

    /** Desenho do clima gerado por tools/icones_clima.py (res/drawable/w_*.xml). */
    Drawable weatherIcon(String name) {
        int id = getResources().getIdentifier(name, "drawable", getPackageName());
        return id == 0 ? null : getResources().getDrawable(id, getTheme());
    }

    void showWeather(Data.Weather w) {
        wIcon.setImageDrawable(weatherIcon(Data.iconName(w.code, w.isDay)));
        wTemp.setText(w.temp + "°");
        wCity.setText(w.city + " · " + Data.describe(w.code));
        wInfo.setText("Sensação " + w.feels + "° · Umidade " + w.humidity + "%");
        weatherDays.removeAllViews();
        for (int i = 0; i < Math.min(4, w.days.size()); i++) {
            Data.Day d = w.days.get(i);
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(px(10), 0, px(10), 0);
            TextView dn = text(12, MUTED, true);
            dn.setText(d.dow);
            ImageView di = new ImageView(this);
            di.setImageDrawable(weatherIcon(Data.iconName(d.code, true)));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(px(28), px(28));
            ilp.topMargin = px(4);
            ilp.bottomMargin = px(4);
            di.setLayoutParams(ilp);
            TextView dt = text(13, TEXT, false);
            dt.setText(d.max + "° " + d.min + "°");
            TextView dr = text(11, ACCENT, false);
            dr.setText(d.rain > 0 ? " " + d.rain + "%" : " ");
            if (d.rain > 0) {
                Drawable drop = weatherIcon("w_drop");
                if (drop != null) { drop.setBounds(0, 0, px(11), px(11)); dr.setCompoundDrawables(drop, null, null, null); }
            }
            c.addView(dn);
            c.addView(di);
            c.addView(dt);
            c.addView(dr);
            weatherDays.addView(c);
        }
        weatherBox.setVisibility(on("weather") ? View.VISIBLE : View.GONE);
    }

    void showNews(int i) {
        if (!on("news") || news.isEmpty()) {
            newsBar.setVisibility(View.GONE);
            return;
        }
        newsBar.setVisibility(View.VISIBLE);
        newsIndex = Math.floorMod(i, news.size());
        final String s = news.get(newsIndex);
        newsText.animate().alpha(0f).setDuration(180).withEndAction(() -> {
            newsText.setText(s);
            newsText.animate().alpha(1f).setDuration(220).start();
        }).start();
    }

    void renderMovies() {
        boolean show = on("movies");
        fillTitles(trendRow, show ? trending : Collections.<Data.Title>emptyList(), false);
        fillTitles(cinemaRow, show ? cinema : Collections.<Data.Title>emptyList(), true);
        if (heroIndex < 0 || !show) showHero(0);
    }

    void fillTitles(Row r, List<Data.Title> list, boolean inCinema) {
        String keep = focusedKey(r.items);
        r.items.removeAllViews();
        for (Data.Title t : list) r.items.addView(posterCard(t, inCinema));
        r.show(!list.isEmpty());
        refocus(keep, r.items);
    }

    View posterCard(final Data.Title t, final boolean inCinema) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        FrameLayout frame = new FrameLayout(this);
        GradientDrawable bg = cardBg();
        frame.setBackground(bg);
        frame.setPadding(px(3), px(3), px(3), px(3));
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setClipToOutline(true);
        frame.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        Img.load(iv, Data.IMG + "w342" + t.poster, px(128), px(192), false);
        if (t.rating > 0) {
            TextView r = text(12, TEXT, true);
            r.setText(String.format(ptBR, "★ %.1f", t.rating));
            r.setPadding(px(6), px(2), px(6), px(2));
            GradientDrawable rb = new GradientDrawable();
            rb.setColor(0xCC0B0F17);
            rb.setCornerRadius(px(6));
            r.setBackground(rb);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
            lp.setMargins(px(7), px(7), 0, 0);
            frame.addView(r, lp);
        }
        card.addView(frame, new LinearLayout.LayoutParams(px(128), px(192)));
        TextView name = text(13, MUTED, false);
        name.setText(t.title);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(px(2), px(8), 0, 0);
        card.addView(name, new LinearLayout.LayoutParams(px(128), -2));

        String key = (inCinema ? "cin:" : "trd:") + t.id;
        card.setTag(R_KEY, key);
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnFocusChangeListener((x, has) -> {
            bg.setColor(has ? TILE_FOCUS : TILE);
            bg.setStroke(has ? px(3) : 0, ACCENT);
            frame.animate().scaleX(has ? 1.07f : 1f).scaleY(has ? 1.07f : 1f).setDuration(110).start();
            card.setTranslationZ(has ? px(6) : 0);
            name.setTextColor(has ? TEXT : MUTED);
            if (has) lastFocusKey = key;
        });
        card.setOnClickListener(v -> showTitle(t, inCinema));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(128), -2);
        lp.rightMargin = px(18);
        card.setLayoutParams(lp);
        return card;
    }

    void showHero(int i) {
        List<Data.Title> pool = new ArrayList<>();
        for (Data.Title t : trending) if (t.backdrop != null) pool.add(t);
        if (!on("movies") || pool.isEmpty()) {
            heroIndex = -1;
            heroCurrent = null;
            backdrop.setImageDrawable(null);
            heroTag.setText(on("movies") ? "DICA" : "");
            heroTitle.setText(on("movies") ? "Filmes e séries em alta" : "Boa sessão!");
            heroMeta.setText("");
            heroOverview.setText(on("movies")
                    ? "Abra Ajustes e cole a sua chave gratuita do TMDB (themoviedb.org › Configurações › API) "
                      + "para ver os destaques da semana, lançamentos nos cinemas e onde assistir."
                    : "");
            heroWhere.setText("");
            return;
        }
        int total = Math.min(8, pool.size());
        heroIndex = Math.floorMod(i, total);
        final Data.Title t = pool.get(heroIndex);
        heroCurrent = t;
        backdrop.animate().alpha(0f).setDuration(250).withEndAction(() ->
                Img.load(backdrop, Data.IMG + "w1280" + t.backdrop, px(1280), px(500), false)).start();
        heroTag.setText("EM ALTA NA SEMANA");
        heroTitle.setText(t.title);
        heroMeta.setText(meta(t));
        heroOverview.setText(t.overview.isEmpty() ? "Sem sinopse em português." : t.overview);
        heroWhere.setText("");
        withProviders(t, list -> {
            if (heroIndex >= 0 && pool.size() > heroIndex && pool.get(heroIndex) == t)
                heroWhere.setText(list.isEmpty() ? "" : "Onde assistir: " + TextUtils.join(", ", names(list)));
        });
    }

    static List<String> names(List<Data.Provider> list) {
        List<String> n = new ArrayList<>();
        for (Data.Provider p : list) n.add(p.name);
        return n;
    }

    String genres(Data.Title t) {
        List<String> g = new ArrayList<>();
        for (int id : t.genres) {
            String n = Data.genreName(id);
            if (n != null && g.size() < 3) g.add(n);
        }
        return TextUtils.join(", ", g);
    }

    String meta(Data.Title t) {
        StringBuilder sb = new StringBuilder();
        if (t.rating > 0) sb.append(String.format(ptBR, "★ %.1f", t.rating));
        if (!t.year.isEmpty()) sb.append(sb.length() > 0 ? "  ·  " : "").append(t.year);
        sb.append(sb.length() > 0 ? "  ·  " : "").append("tv".equals(t.type) ? "Série" : "Filme");
        return sb.toString();
    }

    interface ListCallback { void done(List<Data.Provider> list); }

    void withProviders(final Data.Title t, final ListCallback cb) {
        final String k = t.type + t.id;
        List<Data.Provider> cached = providerCache.get(k);
        if (cached != null) { cb.done(cached); return; }
        final String key = tmdbKey();
        io.execute(() -> {
            List<Data.Provider> list = Data.providers(key, t);
            providerCache.put(k, list);
            ui.post(() -> cb.done(list));
        });
    }

    // ------------------------------------------------------------ tela de detalhes (com arte)

    FrameLayout detail;
    ImageView dBack, dPoster;
    TextView dTag, dTitle, dMeta, dOverview, dWhere, dHint;
    LinearLayout dProviders, dButtons;
    Data.Title dCurrent;

    View buildDetail() {
        detail = new FrameLayout(this);
        detail.setBackgroundColor(BG_TOP);
        detail.setVisibility(View.GONE);
        detail.setClickable(true);
        detail.setElevation(px(30));   // por cima da faixa de notícias

        dBack = new ImageView(this);
        dBack.setScaleType(ImageView.ScaleType.CENTER_CROP);
        detail.addView(dBack, new FrameLayout.LayoutParams(-1, -1));
        View s1 = new View(this);
        s1.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF70B0F17, 0xE00B0F17, 0x880B0F17, 0x220B0F17}));
        detail.addView(s1, new FrameLayout.LayoutParams(-1, -1));
        View s2 = new View(this);
        s2.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x000B0F17, 0x000B0F17, 0xEE0B0F17}));
        detail.addView(s2, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(72), px(40), px(72), px(40));
        row.setClipChildren(false);

        FrameLayout pf = new FrameLayout(this);
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(TILE);
        pbg.setCornerRadius(px(14));
        pf.setBackground(pbg);
        pf.setClipToOutline(true);
        pf.setElevation(px(18));
        dPoster = new ImageView(this);
        dPoster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pf.addView(dPoster, new FrameLayout.LayoutParams(-1, -1));
        row.addView(pf, new LinearLayout.LayoutParams(px(250), px(375)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(50), 0, 0, 0);
        col.setClipChildren(false);
        dTag = text(14, ACCENT, true);
        dTag.setLetterSpacing(0.14f);
        dTitle = text(44, TEXT, true);
        dTitle.setMaxLines(2);
        dTitle.setEllipsize(TextUtils.TruncateAt.END);
        dTitle.setPadding(0, px(10), 0, px(12));
        dMeta = text(17, 0xFFC9D1DC, false);
        dOverview = text(18, 0xFFE3E7EE, false);
        dOverview.setMaxLines(6);
        dOverview.setEllipsize(TextUtils.TruncateAt.END);
        dOverview.setLineSpacing(px(5), 1f);
        dOverview.setPadding(0, px(18), 0, px(20));
        dWhere = text(13, MUTED, true);
        dWhere.setLetterSpacing(0.12f);
        dProviders = new LinearLayout(this);
        dProviders.setOrientation(LinearLayout.HORIZONTAL);
        dProviders.setGravity(Gravity.CENTER_VERTICAL);
        dProviders.setPadding(0, px(10), 0, 0);
        dButtons = new LinearLayout(this);
        dButtons.setOrientation(LinearLayout.HORIZONTAL);
        dButtons.setPadding(0, px(28), 0, 0);
        dButtons.setClipChildren(false);
        dHint = text(14, MUTED, false);
        dHint.setPadding(px(2), px(14), 0, 0);
        col.addView(dTag);
        col.addView(dTitle, new LinearLayout.LayoutParams(px(760), -2));
        col.addView(dMeta);
        col.addView(dOverview, new LinearLayout.LayoutParams(px(720), -2));
        col.addView(dWhere);
        col.addView(dProviders);
        col.addView(dButtons);
        col.addView(dHint);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        detail.addView(row, new FrameLayout.LayoutParams(-1, -1));
        return detail;
    }

    boolean detailOpen() { return detail.getVisibility() == View.VISIBLE; }

    /** Tela de detalhes do filme/série, com a arte de fundo, pôster e botões. */
    void showTitle(final Data.Title t, final boolean inCinema) {
        dCurrent = t;
        String bg = t.backdrop != null ? Data.IMG + "w1280" + t.backdrop : Data.IMG + "w780" + t.poster;
        Img.load(dBack, bg, px(1280), px(720), false);
        Img.load(dPoster, Data.IMG + "w500" + t.poster, px(250), px(375), false);
        dTag.setText(inCinema ? "NOS CINEMAS" : "EM ALTA NA SEMANA");
        dTitle.setText(t.title);
        String g = genres(t);
        dMeta.setText(meta(t) + (g.isEmpty() ? "" : "  ·  " + g));
        dOverview.setText(t.overview.isEmpty() ? "Sem sinopse em português." : t.overview);
        dWhere.setText("ONDE ASSISTIR");
        dProviders.removeAllViews();
        TextView loading = text(15, MUTED, false);
        loading.setText("Procurando…");
        dProviders.addView(loading);
        detailButtons(t, Collections.<Data.Provider>emptyList());

        content.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        detail.setAlpha(0f);
        detail.setVisibility(View.VISIBLE);
        detail.animate().alpha(1f).setDuration(220).start();
        if (dButtons.getChildCount() > 0) dButtons.getChildAt(0).requestFocus();

        withProviders(t, list -> {
            if (dCurrent != t || !detailOpen()) return;
            dProviders.removeAllViews();
            if (list.isEmpty()) {
                TextView none = text(15, 0xFFC9D1DC, false);
                none.setText(inCinema ? "Em cartaz nos cinemas" : "Não está em streaming por assinatura no Brasil");
                dProviders.addView(none);
            } else {
                for (Data.Provider p : list) dProviders.addView(providerChip(p));
            }
            int focused = -1;
            for (int i = 0; i < dButtons.getChildCount(); i++) if (dButtons.getChildAt(i).hasFocus()) focused = i;
            detailButtons(t, list);
            int idx = Math.max(0, Math.min(focused, dButtons.getChildCount() - 1));
            if (dButtons.getChildCount() > 0) dButtons.getChildAt(idx).requestFocus();
        });
    }

    View providerChip(Data.Provider p) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(px(6), px(6), px(14), px(6));
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(0x552A3850);
        cb.setCornerRadius(px(22));
        chip.setBackground(cb);
        ImageView logo = new ImageView(this);
        logo.setClipToOutline(true);
        GradientDrawable lb = new GradientDrawable();
        lb.setCornerRadius(px(8));
        logo.setBackground(lb);
        Img.load(logo, p.logo, px(30), px(30), false);
        chip.addView(logo, new LinearLayout.LayoutParams(px(30), px(30)));
        TextView n = text(15, TEXT, false);
        n.setText(p.name);
        n.setPadding(px(10), 0, 0, 0);
        chip.addView(n);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = px(10);
        chip.setLayoutParams(lp);
        return chip;
    }

    void detailButtons(final Data.Title t, List<Data.Provider> providers) {
        dButtons.removeAllViews();
        boolean hasRtv = installed(RTV);
        if (hasRtv) dButtons.addView(detailButton("▶  Abrir no RTV", v -> openInRtv(t)));
        List<App> targets = matchApps(names(providers));
        for (int i = 0; i < Math.min(2, targets.size()); i++) {
            final App a = targets.get(i);
            dButtons.addView(detailButton((hasRtv || i > 0 ? "" : "▶  ") + "Abrir no " + a.label, v -> {
                closeDetail();
                launch(a);
            }));
        }
        dButtons.addView(detailButton("Voltar", v -> closeDetail()));
        dHint.setText(hasRtv ? "No RTV: " + ("tv".equals(t.type) ? "Séries" : "Filmes") + " › Buscar… › \""
                + rtvQuery(t) + "\"" : "");
    }

    TextView detailButton(String label, View.OnClickListener click) {
        final TextView b = text(17, TEXT, true);
        b.setText(label);
        b.setPadding(px(26), px(14), px(26), px(14));
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnClickListener(click);
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(12));
        bg.setColor(0x40FFFFFF);
        b.setBackground(bg);
        b.setOnFocusChangeListener((v, has) -> {
            bg.setColor(has ? ACCENT : 0x40FFFFFF);
            b.setTextColor(has ? 0xFF0B0F17 : TEXT);
            v.animate().scaleX(has ? 1.06f : 1f).scaleY(has ? 1.06f : 1f).setDuration(110).start();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = px(14);
        b.setLayoutParams(lp);
        return b;
    }

    void closeDetail() {
        if (!detailOpen()) return;
        dCurrent = null;
        detail.animate().alpha(0f).setDuration(180).withEndAction(() -> {
            detail.setVisibility(View.GONE);
            dBack.setImageDrawable(null);
            dPoster.setImageDrawable(null);
        }).start();
        content.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        View back = findByKey(content, lastFocusKey);
        if (back != null) back.requestFocus();
    }

    boolean installed(String pkg) {
        try { getPackageManager().getApplicationInfo(pkg, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static final String RTV = "com.meuiptv.app";

    /**
     * Abre o RTV e mostra o que procurar. O RTV não aceita links diretos nem comandos de
     * outro app (só controle/toque de verdade), então a busca em si fica com a pessoa.
     * Sugere a parte principal do nome ("Duna: Parte Três" -> "Duna"), porque o RTV
     * nomeia diferente às vezes ("Parte 3", "[L]", "4K").
     */
    static String rtvQuery(Data.Title t) {
        String q = t.title.split(":|\\s[–-]\\s|\\(")[0].trim();   // mantém "Homem-Aranha" inteiro
        return q.length() < 2 ? t.title : q;
    }

    void openInRtv(Data.Title t) {
        String q = rtvQuery(t);
        String where = "tv".equals(t.type) ? "Séries" : "Filmes";
        closeDetail();
        Intent launch = getPackageManager().getLeanbackLaunchIntentForPackage(RTV);
        if (launch == null) launch = getPackageManager().getLaunchIntentForPackage(RTV);
        if (launch == null) return;
        prefs.edit().putInt("c_" + RTV, prefs.getInt("c_" + RTV, 0) + 1).apply();
        open(launch);
        final String msg = "No RTV: " + where + " › Buscar… › digite \"" + q + "\"";
        Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show();
        ui.postDelayed(() -> Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show(), 3600);
    }

    static String norm(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return n.replaceAll("[^a-z0-9]", "").replace("plus", "").replace("amazon", "");
    }

    /** Liga o nome do streaming (TMDB) a um app instalado, ex.: "Amazon Prime Video" -> Prime Video. */
    List<App> matchApps(List<String> providers) {
        List<App> out = new ArrayList<>();
        for (String p : providers) {
            String np = norm(p);
            if (np.length() < 3) continue;
            for (App a : apps) {
                String na = norm(a.label);
                if (na.length() < 3 || out.contains(a)) continue;
                if (na.contains(np) || np.contains(na)) { out.add(a); break; }
            }
        }
        return out;
    }

    // ------------------------------------------------------------ futebol

    void renderFootball() {
        String keep = focusedKey(footRow.items);
        footRow.items.removeAllViews();
        if (on("football")) for (Data.Match m : matches) footRow.items.addView(matchCard(m));
        footRow.show(on("football") && !matches.isEmpty());
        refocus(keep, footRow.items);
    }

    View matchCard(final Data.Match m) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(px(14), px(10), px(14), px(10));
        GradientDrawable bg = cardBg();
        c.setBackground(bg);
        String key = "foot:" + m.home + m.away + m.time;
        c.setTag(R_KEY, key);
        focusFx(c, bg, key);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView lg = text(11, MUTED, true);
        lg.setText(m.league.toUpperCase(ptBR));
        lg.setSingleLine(true);
        lg.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(lg, new LinearLayout.LayoutParams(0, -2, 1));
        TextView st = text(11, MUTED, true);
        if ("in".equals(m.state)) {
            st.setText("● AO VIVO " + m.clock);
            st.setTextColor(LIVE);
        } else if ("post".equals(m.state)) {
            st.setText("ENCERRADO");
        } else {
            st.setText(when(m.time));
            st.setTextColor(ACCENT);
        }
        top.addView(st);
        c.addView(top);

        boolean showScore = !"pre".equals(m.state);
        c.addView(teamLine(m.home, m.homeLogo, showScore ? m.homeScore : ""));
        c.addView(teamLine(m.away, m.awayLogo, showScore ? m.awayScore : ""));
        c.setOnClickListener(v -> Toast.makeText(this,
                m.home + " x " + m.away + " · " + m.league, Toast.LENGTH_SHORT).show());
        c.setLayoutParams(rowLp(260, 108));
        return c;
    }

    // ------------------------------------------------------------ NBA

    void renderNba() {
        String keep = focusedKey(nbaRow.items);
        nbaRow.items.removeAllViews();
        if (on("nba")) for (Data.Match m : nba) nbaRow.items.addView(nbaCard(m));
        nbaRow.show(on("nba") && !nba.isEmpty());
        refocus(keep, nbaRow.items);
    }

    /** Card de jogo da NBA: visitante em cima (padrão americano), campanha do time e placar. */
    View nbaCard(final Data.Match m) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(px(14), px(10), px(14), px(10));
        GradientDrawable bg = cardBg();
        c.setBackground(bg);
        String key = "nba:" + m.away + m.home + m.time;
        c.setTag(R_KEY, key);
        focusFx(c, bg, key);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView lg = text(11, MUTED, true);
        lg.setText("🏀 NBA");
        top.addView(lg, new LinearLayout.LayoutParams(0, -2, 1));
        TextView st = text(11, MUTED, true);
        if ("in".equals(m.state)) {
            st.setText("● " + Data.nbaClock(m));
            st.setTextColor(LIVE);
        } else if ("post".equals(m.state)) {
            st.setText("FINAL");
        } else {
            st.setText(when(m.time));
            st.setTextColor(ACCENT);
        }
        top.addView(st);
        c.addView(top);

        boolean pre = "pre".equals(m.state), post = "post".equals(m.state);
        int as = parse(m.awayScore), hs = parse(m.homeScore);
        c.addView(teamLine(m.away, m.awayLogo, pre ? "" : m.awayScore, m.awayRecord, post && as < hs));
        c.addView(teamLine(m.home, m.homeLogo, pre ? "" : m.homeScore, m.homeRecord, post && hs < as));
        c.setOnClickListener(v -> Toast.makeText(this, m.away + " @ " + m.home
                + ("in".equals(m.state) ? " · " + Data.nbaClock(m) : ""), Toast.LENGTH_SHORT).show());
        c.setLayoutParams(rowLp(280, 108));
        return c;
    }

    static int parse(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    View teamLine(String name, String logo, String score, String record, boolean loser) {
        LinearLayout l = (LinearLayout) teamLine(name, logo, score);
        TextView n = (TextView) l.getChildAt(1);
        if (record != null && !record.isEmpty()) {
            TextView r = text(12, MUTED, false);
            r.setText(record);
            r.setPadding(0, 0, px(10), 0);
            l.addView(r, 2);
        }
        if (loser) {
            n.setTextColor(MUTED);
            ((TextView) l.getChildAt(l.getChildCount() - 1)).setTextColor(MUTED);
        }
        return l;
    }

    View teamLine(String name, String logo, String score) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, px(8), 0, 0);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Img.load(iv, logo, px(24), px(24), true);
        l.addView(iv, new LinearLayout.LayoutParams(px(24), px(24)));
        TextView n = text(15, TEXT, false);
        n.setText(name);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setPadding(px(10), 0, px(8), 0);
        l.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
        TextView s = text(18, TEXT, true);
        s.setText(score);
        l.addView(s);
        return l;
    }

    String when(long t) {
        Calendar now = Calendar.getInstance(), c = Calendar.getInstance();
        c.setTimeInMillis(t);
        String hour = new SimpleDateFormat("HH:mm", ptBR).format(new Date(t));
        int days = c.get(Calendar.DAY_OF_YEAR) - now.get(Calendar.DAY_OF_YEAR)
                + 365 * (c.get(Calendar.YEAR) - now.get(Calendar.YEAR));
        if (days == 0) return "HOJE " + hour;
        if (days == 1) return "AMANHÃ " + hour;
        String dow = new SimpleDateFormat("EEE dd/MM", ptBR).format(new Date(t)).replace(".", "");
        return dow.toUpperCase(ptBR) + " " + hour;
    }

    // ================================================================ ajustes

    // ================================================================ tela inicial (HomeGuard)

    static final String GUARD = "com.lisinho.fire/com.lisinho.fire.HomeGuard";
    boolean guardAsked;          // já perguntou nesta execução
    AlertDialog guardDlg;

    /** O serviço de acessibilidade que troca a tela da Amazon pelo Lisinho está ligado? */
    boolean guardOn() {
        try {
            if (Settings.Secure.getInt(getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) return false;
            String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (s == null) return false;
            for (String part : s.split(":")) {
                ComponentName c = ComponentName.unflattenFromString(part.trim());
                if (c != null && c.getPackageName().equals(getPackageName())
                        && c.getClassName().equals(HomeGuard.class.getName())) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    void updateGuardPill() {
        if (guardBtn != null) guardBtn.setVisibility(guardOn() ? View.GONE : View.VISIBLE);
    }

    /** Na primeira vez (e a cada abertura, até a pessoa dizer "não mostrar mais"), explica como ativar. */
    final Runnable askGuard = () -> {
        if (guardAsked || guardOn() || prefs.getBoolean("guard_never", false) || isFinishing()) return;
        if (detailOpen()) return;
        guardAsked = true;
        showGuardHelp();
    };

    void showGuardHelp() {
        if (guardDlg != null && guardDlg.isShowing()) return;
        if (guardOn()) {
            Toast.makeText(this, "Já está ativo: o botão Home abre o Lisinho Fire.", Toast.LENGTH_LONG).show();
            updateGuardPill();
            return;
        }
        TextView msg = text(15, TEXT, false);
        msg.setLineSpacing(px(4), 1f);
        msg.setPadding(px(28), px(14), px(28), px(6));
        msg.setText("O Fire TV não deixa trocar a tela inicial direto. Para o botão Home abrir o Lisinho Fire, "
                + "ligue o serviço \"Lisinho Fire - tela inicial\" na acessibilidade (é só uma vez):\n\n"
                + "1.  Aperte \"Abrir acessibilidade\" abaixo\n"
                + "2.  Escolha \"Lisinho Fire - tela inicial\"\n"
                + "3.  Ligue e confirme\n\n"
                + "Se ele não aparecer na lista, ative pelo computador com o script instalar.ps1 do projeto "
                + "(github.com/littlerogger/lisinho-tv) ou com o comando ADB:\n"
                + "adb shell settings put secure enabled_accessibility_services " + GUARD + "\n"
                + "adb shell settings put secure accessibility_enabled 1");
        ScrollView sv = new ScrollView(this);
        sv.addView(msg);
        guardDlg = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Usar como tela inicial")
                .setView(sv)
                .setPositiveButton("Abrir acessibilidade", (d, w) -> openAccessibility())
                .setNegativeButton("Agora não", null)
                .setNeutralButton("Não mostrar mais", (d, w) -> {
                    prefs.edit().putBoolean("guard_never", true).apply();
                    Toast.makeText(this, "Dá para ativar depois em Opções, no fim da tela.", Toast.LENGTH_LONG).show();
                })
                .show();
    }

    void openAccessibility() {
        Intent[] tries = {
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                new Intent(Settings.ACTION_SETTINGS)
        };
        for (Intent i : tries) {
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (Exception ignored) { }
        }
        Toast.makeText(this, "Não deu para abrir as configurações. Use o script instalar.ps1 no PC.",
                Toast.LENGTH_LONG).show();
    }

    // ================================================================ atualização pelo GitHub

    AlertDialog updDlg;

    /** Procura uma versão nova na última Release. manual = veio do botão (avisa mesmo sem novidade). */
    void checkUpdate(final boolean manual) {
        if (!inflight.add("update")) return;
        prefs.edit().putLong("upd_check", System.currentTimeMillis()).apply();
        if (manual) Toast.makeText(this, "Procurando atualização…", Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            try {
                final Updater.Release r = Updater.latest();
                final String cur = Updater.current(this);
                ui.post(() -> {
                    boolean newer = r != null && Updater.compare(r.version, cur) > 0;
                    if (!newer) {
                        if (manual) Toast.makeText(this, "Você já tem a versão mais nova (" + cur + ").", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (!manual && r.version.equals(prefs.getString("upd_skip", ""))) return;
                    offerUpdate(r, cur);
                });
            } catch (Exception e) {
                if (manual) ui.post(() -> Toast.makeText(this, "Não deu para procurar agora. Confira a internet.", Toast.LENGTH_LONG).show());
            } finally {
                inflight.remove("update");
            }
        });
    }

    void offerUpdate(final Updater.Release r, String cur) {
        if (updDlg != null && updDlg.isShowing()) return;
        if (isFinishing()) return;
        String notes = r.notes.replaceAll("[*#`>]", "").trim();
        if (notes.length() > 500) notes = notes.substring(0, 500) + "…";
        updDlg = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Atualização do Lisinho Fire")
                .setMessage("Versão " + r.version + " disponível (você tem a " + cur + ")."
                        + (notes.isEmpty() ? "" : "\n\n" + notes)
                        + "\n\nAo atualizar, o Fire TV pede uma confirmação: escolha Instalar.")
                .setPositiveButton("Atualizar agora", (d, w) -> {
                    Toast.makeText(this, "Baixando a versão " + r.version + "…", Toast.LENGTH_LONG).show();
                    io.execute(() -> {
                        try { Updater.install(getApplicationContext(), r); }
                        catch (Exception e) {
                            ui.post(() -> Toast.makeText(this, "Não deu para baixar a atualização.", Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .setNegativeButton("Depois", null)
                .setNeutralButton("Pular esta versão", (d, w) -> prefs.edit().putString("upd_skip", r.version).apply())
                .show();
    }

    void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(28), px(16), px(28), px(4));

        TextView h1 = text(14, MUTED, false);
        h1.setText("Chave do TMDB (opcional). Os filmes e séries já funcionam sem ela. "
                + "Se quiser usar a sua, crie grátis em themoviedb.org › Configurações › API "
                + "(serve a \"Chave da API\" ou o \"Token de leitura\").");
        box.addView(h1);
        final EditText key = new EditText(this);
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        key.setHint("Vazio = usar a do Lisinho");
        key.setText(prefs.getString("tmdb_key", ""));
        box.addView(key);

        TextView h2 = text(14, MUTED, false);
        h2.setText("Cidade do clima (deixe vazio para detectar pela internet)");
        h2.setPadding(0, px(14), 0, 0);
        box.addView(h2);
        final EditText city = new EditText(this);
        city.setSingleLine(true);
        city.setHint("Ex.: Campinas");
        city.setText(prefs.getString("city", ""));
        box.addView(city);

        final CheckBox cW = check("Clima", "weather"), cM = check("Filmes e séries", "movies"),
                cF = check("Futebol", "football"), cB = check("NBA", "nba"), cN = check("Notícias do g1", "news");
        LinearLayout checks = new LinearLayout(this);
        checks.setOrientation(LinearLayout.HORIZONTAL);
        checks.setPadding(0, px(14), 0, 0);
        checks.addView(cW);
        checks.addView(cM);
        checks.addView(cF);
        checks.addView(cB);
        checks.addView(cN);
        box.addView(checks);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Ajustes do Lisinho Fire")
                .setView(sv)
                .setNegativeButton("Cancelar", null)
                .setNeutralButton("Receber pelo celular/PC", (d, w) -> receiveFromPhone())
                .setPositiveButton("Salvar", (d, w) -> {
                    prefs.edit()
                            .putBoolean("show_weather", cW.isChecked()).putBoolean("show_movies", cM.isChecked())
                            .putBoolean("show_football", cF.isChecked()).putBoolean("show_news", cN.isChecked())
                            .putBoolean("show_nba", cB.isChecked())
                            .apply();
                    applySettings(key.getText().toString().trim(), city.getText().toString().trim());
                })
                .show();
    }

    /** Salva chave/cidade e recarrega o que mudou. city == null mantém a cidade atual. */
    void applySettings(String newKey, String newCity) {
        if (newCity == null) newCity = prefs.getString("city", "");
        boolean keyChanged = !newKey.equals(prefs.getString("tmdb_key", ""));
        boolean cityChanged = !newCity.equals(prefs.getString("city", ""));
        prefs.edit().putString("tmdb_key", newKey).putString("city", newCity).apply();
        if (keyChanged) {
            store.delete("trending");
            store.delete("cinema");
            trending = new ArrayList<>();
            cinema = new ArrayList<>();
            providerCache.clear();
        }
        if (cityChanged) store.delete("weather");
        applyVisibility();
        showHero(0);
        refresh(keyChanged || cityChanged);
    }

    /** Abre o recebimento pela rede: a pessoa cola a chave no navegador do celular/PC. */
    void receiveFromPhone() {
        final AlertDialog[] dlg = new AlertDialog[1];
        final KeyServer srv = new KeyServer((k, c) -> ui.post(() -> {
            applySettings(k, c.isEmpty() ? null : c);
            if (dlg[0] != null) dlg[0].dismiss();
            Toast.makeText(this, "Chave do TMDB recebida! Carregando filmes...", Toast.LENGTH_LONG).show();
        }));
        String ip = KeyServer.localIp();
        try {
            if (ip == null) throw new Exception("sem rede");
            srv.start();
        } catch (Exception e) {
            Toast.makeText(this, "Não deu para abrir o recebimento pela rede.", Toast.LENGTH_LONG).show();
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(28), px(16), px(28), px(8));
        TextView a = text(16, MUTED, false);
        a.setText("No celular ou PC conectado ao mesmo Wi-Fi, abra no navegador:");
        TextView url = text(30, ACCENT, true);
        url.setText("http://" + ip + ":" + KeyServer.PORT);
        url.setPadding(0, px(14), 0, px(14));
        TextView b = text(16, MUTED, false);
        b.setText("e digite este código:");
        TextView pin = text(44, TEXT, true);
        pin.setText(srv.pin);
        pin.setLetterSpacing(0.3f);
        pin.setPadding(0, px(10), 0, px(10));
        TextView c = text(14, MUTED, false);
        c.setText("Cole a chave lá e toque em \"Enviar para a TV\". Esta janela fecha sozinha quando chegar.");
        box.addView(a);
        box.addView(url);
        box.addView(b);
        box.addView(pin);
        box.addView(c);
        dlg[0] = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Receber pelo celular ou PC")
                .setView(box)
                .setNegativeButton("Fechar", null)
                .create();
        dlg[0].setOnDismissListener(d -> srv.stop());
        dlg[0].show();
    }

    CheckBox check(String label, String what) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setChecked(on(what));
        c.setPadding(0, 0, px(18), 0);
        return c;
    }

    // ================================================================ memória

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
            ram.setText("RAM livre " + now + " MB");
            Toast.makeText(this, "Memória liberada: +" + Math.max(0, now - before) + " MB (livre: " + now + " MB)",
                    Toast.LENGTH_SHORT).show();
        }, 900);
    }
}
