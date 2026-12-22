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
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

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
 * Lisinho Fire: tela inicial para o Fire TV. O topo mostra a arte do item em foco e as fileiras ficam embaixo:
 * apps, "Agora", Top 10, cinemas, minha lista, futebol, NBA e notícias. O desenho é o mesmo do app da LG
 * (medidas em uma tela de 1920 px, ver Kit). A navegação é própria: as setas andam entre os Cards.
 */
public class MainActivity extends Activity {

    static final long MIN = 60_000L, HOUR = 60 * MIN;
    static final String RTV = "com.meuiptv.app", YOUTUBE = "com.amazon.firetv.youtube";
    static final Set<String> SKIP = new HashSet<>();
    static {
        Collections.addAll(SKIP, "com.amazon.tv.launcher", "com.amazon.tv.settings.v2", "com.android.settings", "com.lisinho.launcher");
    }

    static class App {
        String pkg, cls, label, category;
        Drawable img;
        boolean banner, system;
    }

    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newFixedThreadPool(4);
    final Locale ptBR = new Locale("pt", "BR");
    final Set<String> inflight = Collections.synchronizedSet(new HashSet<>());
    final Map<String, Long> tried = new HashMap<>();

    SharedPreferences prefs;
    Net.Store store;
    Kit k;
    Cards cards;

    // dados
    List<App> apps = new ArrayList<>();
    List<Data.Title> trending = new ArrayList<>(), cinema = new ArrayList<>(), myList = new ArrayList<>();
    List<Sports.Match> football = new ArrayList<>(), nba = new ArrayList<>();
    List<Data.News> news = new ArrayList<>();
    JSONObject weather;
    volatile boolean appsDirty = true;

    // tela
    FrameLayout main, overBox, info, notice;
    final FrameLayout[] bg = new FrameLayout[2];
    View shade;
    Drawable shadeHero, shadeRows;
    TextView clock, dow, date, toast;
    Card weatherBox;
    LinearLayout heroBtns;
    Strip rows;
    final Map<String, Row> R = new LinkedHashMap<>();
    final List<Over> overs = new ArrayList<>();
    Ambient ambient;
    volatile boolean resumed;
    long lastKey = System.currentTimeMillis();

    // foco
    static final int ROW = 0, HERO = 1, WEATHER = 2;
    int zone = ROW;
    Card cur;
    Row curRow;
    boolean fresh = true;   // ninguém mexeu no controle ainda: o foco fica no começo enquanto as fileiras chegam

    // ================================================================ preferências

    boolean on(String what) { return prefs.getBoolean("show_" + what, true); }
    String pref(String key, String def) { return prefs.getString(key, def); }
    void set(String key, String v) { prefs.edit().putString(key, v).apply(); }
    void set(String key, boolean v) { prefs.edit().putBoolean(key, v).apply(); }

    Set<String> names(String key) { return new HashSet<>(prefs.getStringSet(key, Collections.<String>emptySet())); }

    List<String> list(String key) {
        List<String> l = new ArrayList<>();
        try { JSONArray a = new JSONArray(prefs.getString(key, "[]")); for (int i = 0; i < a.length(); i++) l.add(a.getString(i)); }
        catch (JSONException ignored) { }
        return l;
    }
    void setList(String key, List<String> l) { set(key, new JSONArray(l).toString()); }

    void firstRunDefaults() {
        if (prefs.getBoolean("init", false) && !prefs.getBoolean("fix_whasettings", false)) {
            // corrige um teste que tirou "Configurações da Amazon" dos ocultos sem querer
            Set<String> hid = names("hidden");
            hid.add("com.amazon.whasettings");
            prefs.edit().putStringSet("hidden", hid).putBoolean("fix_whasettings", true).apply();
        }
        if (prefs.getBoolean("init", false)) return;
        Set<String> pin = new HashSet<>(), hid = new HashSet<>();
        Collections.addAll(pin, RTV, YOUTUBE, "com.amazon.firebat", "com.globo.globotv");
        Collections.addAll(hid, "com.amazon.tv.earlyaccess", "com.amazon.ftv.profilepicker", "com.amazon.firetv.troubleshooting",
                "com.amazon.whasettings", "com.amazon.ftv.screensaver", "com.amazon.ssm");
        prefs.edit().putStringSet("pinned", pin).putStringSet("hidden", hid).putBoolean("init", true).apply();
    }

    // ================================================================ ciclo de vida

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("fire", MODE_PRIVATE);
        store = new Net.Store(getFilesDir());
        k = new Kit(this);
        cards = new Cards(this);
        Img.init(this);
        firstRunDefaults();
        try { Sports.my = readTeams(pref("myteams", "[]")); } catch (JSONException ignored) { }
        try { myList = Data.parseTitles("{\"results\":" + pref("mylist", "[]") + "}", "movie"); } catch (Exception ignored) { }
        setContentView(buildUi());

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgRx, f);
        showInfo();
        loadCached();
    }

    static List<Sports.Team> readTeams(String s) throws JSONException {
        List<Sports.Team> l = new ArrayList<>();
        JSONArray a = new JSONArray(s);
        for (int i = 0; i < a.length(); i++) l.add(Sports.Team.of(a.getJSONObject(i)));
        return l;
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        lastKey = System.currentTimeMillis();
        ticks = 0;   // volta de outro app já atualizando o que venceu
        ui.removeCallbacks(tick);
        ui.post(tick);
        restartHero();
        if (appsDirty) reloadApps(); else renderAppsIfChanged();
        if (guardWas == null || guardWas != guardOn()) renderOpts();
        ui.removeCallbacks(warm);
        ui.postDelayed(warm, 4000);
        ui.removeCallbacks(askGuard);
        ui.postDelayed(askGuard, 2500);
    }

    @Override protected void onPause() {
        super.onPause();
        resumed = false;
        ui.removeCallbacks(tick);
        ui.removeCallbacks(rotateHero);
        ui.removeCallbacks(askGuard);
        ui.removeCallbacks(warm);
        closeAmbient();
    }

    @Override protected void onDestroy() {
        unregisterReceiver(pkgRx);
        io.shutdownNow();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** Botão Home com o Lisinho aberto: volta para o começo. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        closeAmbient();
        closeAll();
        goHome(false);
    }

    @Override public void onBackPressed() {   // é a tela inicial: não sai
        if (!overs.isEmpty()) {
            Over o = overs.get(overs.size() - 1);
            if (!o.onBack()) closeOver();
            return;
        }
        goHome(false);
    }

    @Override public void onUserInteraction() { lastKey = System.currentTimeMillis(); }

    final BroadcastReceiver pkgRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            appsDirty = true;
            if (resumed) reloadApps();
        }
    };

    int ticks;
    final Runnable tick = new Runnable() {
        @Override public void run() {
            Date now = new Date();
            clock.setText(new SimpleDateFormat("HH:mm", ptBR).format(now));
            dow.setText(Data.cap(new SimpleDateFormat("EEEE", ptBR).format(now)));
            date.setText(new SimpleDateFormat("d 'de' MMMM", ptBR).format(now));
            if (ticks++ % 6 == 0) {
                refresh(false);   // só busca o que estiver vencido
                warnSoon();
                R.get("opts").sub("RAM livre: " + freeMb() + " MB", false);
                if (System.currentTimeMillis() - prefs.getLong("upd_check", 0) > Updater.INTERVAL) checkUpdate(false);
            }
            int idle = Integer.parseInt(pref("idle", "4"));
            if (ambient != null) ambient.step();
            else if (idle > 0 && hasWindowFocus() && System.currentTimeMillis() - lastKey > idle * MIN) { closeAll(); openAmbient(); }
            ui.postDelayed(this, 10_000);
        }
    };

    // ================================================================ montagem da tela

    /** Fileiras na ordem padrão; a pessoa muda a ordem e esconde o que não quer nos Ajustes. */
    static final String[][] ROWS = {{"apps", "Seus apps", "grid"}, {"now", "Agora", "bolt"}, {"trend", "Top 10 da semana", "star"},
            {"cine", "Nos cinemas", "tv"}, {"list", "Minha lista", "check"}, {"foot", "Futebol", "ball"}, {"nba", "NBA", "basket"},
            {"news", "Notícias", "news"}, {"all", "Todos os apps", "grid"}};

    final class Row extends LinearLayout {
        final String id;
        final Strip strip;
        final TextView sub;
        Card mem;
        boolean shown;
        int slid;

        Row(String id, String title, int gap) {
            super(MainActivity.this);
            this.id = id;
            setOrientation(VERTICAL);
            setClipChildren(false);
            setClipToPadding(false);
            LinearLayout h = k.hbox();
            k.add(h, k.shadow(k.text(title, 36, Kit.TEXT, k.c6)), 0);
            sub = k.pill("", 24, 0);
            k.add(h, sub, 8);
            k.add(this, h, 0, -2, 42, 0);
            ((LayoutParams) h.getLayoutParams()).leftMargin = k.px(96);
            strip = new Strip(MainActivity.this, false, k.px(gap));
            LayoutParams lp = new LayoutParams(-2, -2);
            lp.setMargins(k.px(96), k.px(24), 0, k.px(46));
            addView(strip, lp);
            setVisibility(GONE);
        }

        /** A fileira some por transparência sem precisar de uma camada extra na placa de vídeo. */
        @Override public boolean hasOverlappingRendering() { return false; }
        /** Texto ao lado do título: vermelho quando há jogo ao vivo. */
        void sub(String s, boolean live) {
            sub.setVisibility(s == null || s.isEmpty() ? GONE : VISIBLE);
            sub.setText(s);
            sub.setTextColor(live ? 0xFFFFFFFF : Kit.MUTED);
            sub.setBackground(k.round(live ? Kit.LIVE : 0, 8));
        }
        int line(Card c) { return strip.cols > 0 ? strip.indexOfChild(c) / strip.cols : 0; }
    }

    View buildUi() {
        FrameLayout root = k.frame();
        root.setBackgroundColor(Kit.INK);
        getWindow().setBackgroundDrawable(null);
        for (int i = 0; i < 2; i++) root.addView(bg[i] = flat(), new FrameLayout.LayoutParams(-1, -1));

        int i = Kit.INK & 0xFFFFFF;
        shadeHero = k.shade(new Kit.Grad(0, new int[]{0xF0000000 | i, 0x9E000000 | i, i}, new float[]{0, .34f, .66f}),
                new Kit.Grad(90, new int[]{0xA8000000 | i, i}, new float[]{0, .2f}),
                new Kit.Grad(270, new int[]{Kit.INK, 0xF2000000 | i, i}, new float[]{0, .28f, .64f}));
        shadeRows = k.shade(new Kit.Grad(0, new int[]{0xF2000000 | i, 0xA8000000 | i, 0x0D000000 | i}, new float[]{0, .34f, .7f}),
                new Kit.Grad(90, new int[]{0xA8000000 | i, i}, new float[]{0, .2f}),
                new Kit.Grad(270, new int[]{Kit.INK, 0xF7000000 | i, i}, new float[]{0, .4f, .72f}));
        shade = k.fill(shadeHero);
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        main = k.frame();
        root.addView(main, new FrameLayout.LayoutParams(-1, -1));
        rows = new Strip(this, true, 0);
        main.addView(rows, new FrameLayout.LayoutParams(-2, -2));
        buildHeader();
        info = k.at(main, k.frame(), 96, 146, 1200, 346);
        heroBtns = k.at(main, k.hbox(), 96, 514, -2, 68);

        for (String[] d : ROWS) R.put(d[0], new Row(d[0], d[1], 26));
        R.get("all").strip.cols = 7;
        R.get("all").strip.lineGap = k.px(24);
        R.put("opts", new Row("opts", "Opções", 20));
        orderRows();

        overBox = k.frame();
        root.addView(overBox, new FrameLayout.LayoutParams(-1, -1));
        notice = k.frame();
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        np.topMargin = k.px(40);
        root.addView(notice, np);
        toast = k.text("", 27, Kit.INK, k.b6);
        toast.setBackground(k.round(0xFFF4F6F9, 14));
        toast.setPadding(k.px(32), k.px(18), k.px(32), k.px(18));
        toast.setMaxWidth(k.px(1400));
        toast.setGravity(Gravity.CENTER);
        toast.setVisibility(View.GONE);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tp.bottomMargin = k.px(70);
        root.addView(toast, tp);
        return root;
    }

    /** Quadro que muda de transparência sem pedir uma camada do tamanho da tela à placa de vídeo. */
    FrameLayout flat() {
        return new FrameLayout(this) { @Override public boolean hasOverlappingRendering() { return false; } };
    }

    void buildHeader() {
        LinearLayout h = k.at(main, k.hbox(), 96, 44, -2, 84);
        clock = k.add(h, k.text("", 72, Kit.TEXT, k.c5), 0);
        k.add(h, k.fill(k.round(0x3DFFFFFF, 0)), 24, 2, 60, 0);
        LinearLayout d = k.add(h, k.vbox(), 24);
        dow = k.add(d, k.text("", 24, Kit.SOFT, k.b5), 0);
        date = k.add(d, k.text("", 24, Kit.SOFT, k.b5), 1);

        // marca d'água no meio do topo: "lisinho | fire tv" (res/drawable-nodpi/brand.png)
        ImageView brand = k.image(ImageView.ScaleType.FIT_CENTER);
        brand.setImageResource(getResources().getIdentifier("brand", "drawable", getPackageName()));
        brand.setAlpha(.6f);
        brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        k.at(main, brand, 660, 72, 600, 29);

        weatherBox = new Card(k, Card.RING, 16);
        weatherBox.act = () -> { if (weather != null) new Weather(this).show(); };
        weatherBox.setVisibility(View.GONE);
        k.atRight(main, weatherBox, 76, 44, -2, 84);
    }

    // ================================================================ fileiras: ordem e conteúdo

    List<String> rowOrder() {
        List<String> ids = new ArrayList<>(), saved = new ArrayList<>();
        for (String[] r : ROWS) ids.add(r[0]);
        for (String s : list("roworder")) if (ids.contains(s) && !saved.contains(s)) saved.add(s);
        for (int i = 0; i < ids.size(); i++) if (!saved.contains(ids.get(i))) saved.add(Math.min(i, saved.size()), ids.get(i));
        return saved;
    }
    /** O interruptor antigo (Futebol, NBA...) continua valendo para quem já tinha escondido. */
    boolean rowOn(String id) {
        String old = id.equals("trend") || id.equals("cine") ? "movies" : id.equals("foot") ? "football" : id;
        return prefs.getBoolean("row_" + id, prefs.getBoolean("show_" + old, true));
    }
    void orderRows() {
        rows.removeAllViews();
        for (String id : rowOrder()) rows.addView(R.get(id));
        rows.addView(R.get("opts"));
    }
    List<Row> shownRows() {
        List<Row> l = new ArrayList<>();
        for (int i = 0; i < rows.getChildCount(); i++) if (((Row) rows.getChildAt(i)).shown) l.add((Row) rows.getChildAt(i));
        return l;
    }

    /** Troca o conteúdo de uma fileira sem perder o foco nem a rolagem. */
    void fill(String id, List<Card> items, String sub, boolean live) {
        Row r = R.get(id);
        boolean had = cur != null && cur.getParent() == r.strip;
        String key = had ? cur.key : null, mem = r.mem == null ? null : r.mem.key;
        int idx = had ? r.strip.indexOfChild(cur) : 0;
        r.strip.removeAllViews();
        for (Card c : items) r.strip.addView(c);
        r.shown = !items.isEmpty();
        r.setVisibility(r.shown ? View.VISIBLE : View.GONE);
        r.sub(sub, live);
        r.mem = byKey(items, mem);
        if (fresh) {
            if (had) cur = null;
            rows.sync();
            goHome(true);
        } else if (had) {
            Card e = byKey(items, key);
            if (e == null && !items.isEmpty()) e = items.get(Math.min(idx, items.size() - 1));
            cur = null;
            if (e != null) focusItem(e, true); else goHome(true);
        } else {
            rows.sync();
            if (cur == null) goHome(true); else place(true);
        }
    }
    static Card byKey(List<Card> l, String key) {
        if (key != null) for (Card c : l) if (key.equals(c.key)) return c;
        return null;
    }

    // ================================================================ foco e navegação

    void mark(Card c) {
        if (cur != null && cur != c) cur.mark(false);
        boolean again = cur == c && c.marked;
        cur = c;
        if (!again) c.mark(true);
        c.requestFocus();
    }

    void goHome(boolean quiet) {
        Row a = R.get("apps");
        List<Row> l = shownRows();
        Row r = a.shown ? a : l.isEmpty() ? null : l.get(0);
        if (r != null) focusItem((Card) r.strip.getChildAt(0), quiet);
    }

    /** Alturas fixas: no destaque a fileira fica embaixo; nas outras ela sobe e o topo mostra o item em foco. */
    static final int Y_HERO = 622, Y_ROW = 540;
    boolean heroMode() { return zone != ROW || curRow == null || curRow.id.equals("apps") || curRow.id.equals("opts") || curRow.id.equals("all"); }

    void place(boolean instant) {
        List<Row> l = shownRows();
        if (l.isEmpty()) return;
        Row first = zone == ROW && curRow != null && curRow.shown ? curRow : l.get(0);
        int i = l.indexOf(first), line = 0;
        if (first.strip.cols > 0 && cur != null && cur.getParent() == first.strip) {   // grade: a linha em foco sobe
            line = first.line(cur);
            for (int j = 0; j < first.strip.getChildCount(); j++) first.strip.getChildAt(j).setAlpha(j / first.strip.cols < line ? 0 : 1);
        }
        for (Row r : l) r.getChildAt(0).setAlpha(r == first && line > 0 ? 0 : 1);   // o título da grade sai junto com a primeira linha
        float y = k.px(heroMode() ? Y_HERO : Y_ROW) - first.getTop() - (line > 0 ? first.strip.getChildAt(line * first.strip.cols).getTop() : 0);
        rows.animate().cancel();
        if (instant) rows.setTranslationY(y);
        else rows.animate().translationY(y).setDuration(300).setInterpolator(new DecelerateInterpolator(2)).start();
        for (int j = 0; j < l.size(); j++) {
            Row r = l.get(j);
            r.setVisibility(j > i + 2 ? View.INVISIBLE : View.VISIBLE);
            float a = j < i ? 0 : 1;
            r.animate().cancel();
            if (instant) r.setAlpha(a); else if (r.getAlpha() != a) r.animate().alpha(a).setDuration(180).start();
        }
    }

    /** Rola a fileira para o lado só o necessário. */
    void slide(Row r, Card e, boolean instant) {
        int x = e.getLeft(), w = e.getWidth(), s = r.slid, view = k.px(1920 - 192);
        if (r.strip.cols > 0) return;
        if (x - s + w > view) s = x + w - view;
        if (x - s < 0) s = Math.max(0, x);
        r.slid = s;
        r.strip.animate().cancel();
        if (instant) r.strip.setTranslationX(-s);
        else r.strip.animate().translationX(-s).setDuration(260).setInterpolator(new DecelerateInterpolator(2)).start();
    }

    void focusItem(Card e, boolean quiet) {
        Row r = (Row) e.getParent().getParent();
        if (!overs.isEmpty()) { r.mem = e; curRow = r; return; }
        if (r.getVisibility() != View.VISIBLE) r.setVisibility(View.VISIBLE);
        zone = ROW;
        curRow = r;
        r.mem = e;
        mark(e);
        rows.sync();   // o pôster muda de largura ao abrir: as posições têm que valer já
        slide(r, e, quiet);
        place(quiet);
        showInfoSoon();
    }

    List<Card> heroCards() {
        List<Card> l = new ArrayList<>();
        for (int i = 0; i < heroBtns.getChildCount(); i++) if (heroBtns.getChildAt(i) instanceof Card) l.add((Card) heroBtns.getChildAt(i));
        return l;
    }
    boolean focusHero(boolean last) {
        List<Card> b = heroCards();
        if (b.isEmpty()) return false;
        zone = HERO;
        heroBtns.setVisibility(View.VISIBLE);
        mark(b.get(last ? b.size() - 1 : 0));
        place(false);
        showInfoSoon();
        return true;
    }
    boolean focusWeather() {
        if (weatherBox.getVisibility() != View.VISIBLE) return false;
        zone = WEATHER;
        mark(weatherBox);
        place(false);
        showInfoSoon();
        return true;
    }
    void enterRow(Row r) {
        Card e = r.mem != null && r.mem.getParent() == r.strip ? r.mem : (Card) r.strip.getChildAt(0);
        if (e != null) focusItem(e, false);
    }

    void move(int dir) {
        Over o = overs.isEmpty() ? null : overs.get(overs.size() - 1);
        if (o != null) { moveIn(o, dir); return; }
        if (cur == null || cur.getParent() == null) { goHome(false); return; }
        List<Row> l = shownRows();
        boolean side = dir == View.FOCUS_LEFT || dir == View.FOCUS_RIGHT, left = dir == View.FOCUS_LEFT;
        if (zone == WEATHER) {
            if ((dir == View.FOCUS_DOWN || left) && !focusHero(false)) goHome(false);
            return;
        }
        if (zone == HERO) {
            List<Card> b = heroCards();
            int i = b.indexOf(cur);
            if (side) {
                int n = i + (left ? -1 : 1);
                if (n >= 0 && n < b.size()) { mark(b.get(n)); return; }
                heroIdx += left ? -1 : 1;   // passou da ponta: troca o filme do destaque
                restartHero();
                renderHero();
                focusHero(left);
            } else if (dir == View.FOCUS_DOWN) { zone = ROW; if (!l.isEmpty()) enterRow(l.get(0)); }
            else focusWeather();
            return;
        }
        Strip st = curRow.strip;
        int i = st.indexOfChild(cur), n = st.getChildCount();
        if (side) {
            int to = i + (left ? -1 : 1);
            if (to >= 0 && to < n && (st.cols == 0 || to / st.cols == i / st.cols)) focusItem((Card) st.getChildAt(to), false);
            return;
        }
        boolean up = dir == View.FOCUS_UP;
        if (st.cols > 0) {   // dentro da grade
            int to = i + (up ? -st.cols : st.cols);
            if (!up && to >= n && i / st.cols < (n - 1) / st.cols) to = n - 1;
            if (to >= 0 && to < n) { focusItem((Card) st.getChildAt(to), false); return; }
        }
        int to = l.indexOf(curRow) + (up ? -1 : 1);
        if (to < 0) { if (!focusHero(false)) focusWeather(); return; }
        if (to < l.size()) enterRow(l.get(to));
    }

    /** Setas dentro das telas por cima: vai para o vizinho mais próximo naquela direção. */
    void moveIn(Over o, int dir) {
        List<Card> all = new ArrayList<>();
        collect(o.el, all);
        if (all.isEmpty()) return;
        if (cur == null || !all.contains(cur)) { o.focus(all.get(0)); return; }
        int[] p = new int[2], q = new int[2];
        cur.getLocationInWindow(p);
        float al = p[0], at = p[1], ar = al + cur.getWidth(), ab = at + cur.getHeight(), t = k.px(8), bs = Float.MAX_VALUE;
        Card best = null;
        for (Card c : all) {
            if (c == cur || !c.isShown()) continue;
            c.getLocationInWindow(q);
            float bl = q[0], bt = q[1], br = bl + c.getWidth(), bb = bt + c.getHeight(), dx = (bl + br - al - ar) / 2, dy = (bt + bb - at - ab) / 2, s;
            if (dir == View.FOCUS_LEFT || dir == View.FOCUS_RIGHT) {
                if (dir == View.FOCUS_LEFT ? dx >= -t : dx <= t) continue;
                if (bb <= at + t || bt >= ab - t) continue;   // tem que estar na mesma linha
                s = Math.abs(dx) + Math.abs(dy) * 3;
            } else {
                if (dir == View.FOCUS_UP ? bb > at + t * 2 : bt < ab - t * 2) continue;
                s = Math.abs(dy) * 4 + Math.abs(bl - al);
            }
            if (s < bs) { bs = s; best = c; }
        }
        if (best != null) o.focus(best);
    }
    static void collect(ViewGroup g, List<Card> out) {
        if (g.getVisibility() != View.VISIBLE) return;
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof Card) { if (v.getVisibility() == View.VISIBLE) out.add((Card) v); }
            else if (v instanceof ViewGroup) collect((ViewGroup) v, out);
        }
    }

    Card pressed;
    boolean longDone;

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        lastKey = System.currentTimeMillis();
        fresh = false;
        if (ambient != null) {   // qualquer botão sai do descanso (e não faz mais nada)
            if (down) { closeAmbient(); pressed = null; }
            return true;
        }
        boolean ok = c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_NUMPAD_ENTER;
        View f = getCurrentFocus();
        if (f instanceof EditText) {   // digitando a cidade: o teclado cuida, menos ▲▼
            if (c != KeyEvent.KEYCODE_DPAD_UP && c != KeyEvent.KEYCODE_DPAD_DOWN) return super.dispatchKeyEvent(e);
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(), 0);
        }
        Over o = overs.isEmpty() ? null : overs.get(overs.size() - 1);
        if (down && o != null && o.onKey(c)) return true;
        int dir = c == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : c == KeyEvent.KEYCODE_DPAD_RIGHT ? View.FOCUS_RIGHT
                : c == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP : c == KeyEvent.KEYCODE_DPAD_DOWN ? View.FOCUS_DOWN : 0;
        if (dir != 0) { if (down) move(dir); return true; }
        if (ok) {
            if (down) {
                if (e.getRepeatCount() == 0) { pressed = cur; longDone = false; }
                else if (e.isLongPress() && pressed == cur && cur != null && cur.hold != null) { longDone = true; cur.hold.run(); }
            } else {
                Card p = pressed;
                pressed = null;
                if (p != null && p == cur && !longDone) p.performClick();
            }
            return true;
        }
        if (c == KeyEvent.KEYCODE_MENU && cur != null && cur.hold != null) {
            if (!down) cur.hold.run();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    // ================================================================ telas por cima

    void closeOver() {
        if (overs.isEmpty()) return;
        Over o = overs.remove(overs.size() - 1);
        o.closed = true;
        o.onClose();
        overBox.removeView(o.el);
        if (cur != null) cur.mark(false);
        cur = null;
        if (!overs.isEmpty()) {
            Over under = overs.get(overs.size() - 1);
            under.el.setVisibility(View.VISIBLE);
            under.back();
            return;
        }
        main.setVisibility(View.VISIBLE);
        for (FrameLayout b : bg) b.setVisibility(View.VISIBLE);
        Card e = o.from;
        infoKey = "";
        if (e == weatherBox && focusWeather()) return;
        if (e != null && zone == HERO) {
            Card h = byKey(heroCards(), e.key);
            if (h != null) mark(h); else focusHero(false);
            place(true);
            showInfoSoon();
            return;
        }
        if (e != null && e.getParent() == null && curRow != null) {   // a fileira foi redesenhada enquanto a tela estava aberta
            List<Card> l = new ArrayList<>();
            collect(curRow.strip, l);
            Card same = byKey(l, e.key);
            e = same != null ? same : curRow.mem != null && curRow.mem.getParent() != null ? curRow.mem : l.isEmpty() ? null : l.get(0);
        }
        if (e != null && e.getParent() instanceof Strip && e.getParent().getParent() instanceof Row && ((Row) e.getParent().getParent()).shown) focusItem(e, true);
        else goHome(true);
    }
    void closeAll() { while (!overs.isEmpty()) closeOver(); }

    void openAmbient() {
        if (ambient != null) return;
        ambient = new Ambient(this);
        ambient.start();
    }
    void closeAmbient() {
        if (ambient == null) return;
        ambient.stop();
        ambient = null;
        lastKey = System.currentTimeMillis();
    }

    final Runnable hideToast = () -> toast.setVisibility(View.GONE), hideNotice = () -> notice.removeAllViews();
    void say(String s) { say(s, 4000); }
    void say(String s, long ms) {
        toast.setText(s);
        toast.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hideToast);
        ui.postDelayed(hideToast, ms);
    }

    // ================================================================ fundo e topo

    String bgKey = "", infoKey = "";
    int bgTop;

    void swapBg(View v) {
        final FrameLayout a = bg[bgTop], b = bg[bgTop = 1 - bgTop];
        a.animate().cancel();
        b.animate().cancel();
        b.removeAllViews();
        b.addView(v, new FrameLayout.LayoutParams(-1, -1));
        b.setAlpha(0);
        b.animate().alpha(1).setDuration(500).start();
        a.animate().alpha(0).setDuration(600).withEndAction(a::removeAllViews).start();   // solta a imagem antiga
    }
    void bgTitle(Data.Title t) {
        final String key = "t:" + t.key();
        if (key.equals(bgKey)) return;
        bgKey = key;
        Img.get(Data.IMG + "w1280" + (t.backdrop != null ? t.backdrop : t.poster), 1280, 720, true, b -> {
            if (!key.equals(bgKey)) return;
            if (b == null) { bgPlain(); return; }   // sem a imagem, não deixa o fundo do item anterior
            ImageView iv = k.image(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(b);
            swapBg(iv);
        });
    }
    void bgGame(Sports.Match m) {
        String key = "g:" + m.id;
        if (key.equals(bgKey)) return;
        bgKey = key;
        Sports.Sides s = Sports.sides(m);
        FrameLayout f = k.frame();
        f.setBackground(new Kit.Grad(20, new int[]{Kit.INK, Sports.css(Sports.dim(s.ca, .8), 1), Sports.css(Sports.dim(s.cb, .8), 1)}, new float[]{.34f, .6f, 1}));
        k.at(f, cards.logo(s.a, 400), 1060, 130, 340, 340);
        k.at(f, cards.logo(s.b, 400), 1470, 130, 340, 340);
        swapBg(f);
    }
    void bgNews(Data.News n) {
        final String key = "w:" + n.link;
        if (key.equals(bgKey)) return;
        bgKey = key;
        if (n.img.isEmpty()) { swapBg(k.fill(Kit.night())); return; }
        Img.get(n.img, 960, 540, false, b -> {
            if (!key.equals(bgKey)) return;
            if (b == null) { bgPlain(); return; }   // sem a imagem, não deixa o fundo do item anterior
            FrameLayout f = k.frame();
            ImageView iv = k.image(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(b);
            k.at(f, iv, 680, 0, 1240, 698);
            int i = Kit.INK & 0xFFFFFF;
            k.at(f, k.fill(k.shade(new Kit.Grad(0, new int[]{Kit.INK, 0x8C000000 | i, i}, new float[]{0, .3f, .6f}),
                    new Kit.Grad(270, new int[]{Kit.INK, i}, new float[]{0, .45f}))), 676, 0, 1244, 702);
            swapBg(f);
        });
    }
    void bgPlain() {
        if ("plain".equals(bgKey)) return;
        bgKey = "plain";
        swapBg(k.fill(Kit.night()));
    }

    final Runnable infoRun = this::showInfo;
    void showInfoSoon() { ui.removeCallbacks(infoRun); ui.postDelayed(infoRun, 140); }

    void showInfo() {
        if (!overs.isEmpty()) return;
        Object i = heroMode() || cur == null ? null : cur.info;
        shade.setBackground(i == null ? shadeHero : shadeRows);
        heroBtns.setVisibility(i == null ? View.VISIBLE : View.GONE);
        if (i == null) { renderHero(); return; }
        final String key = cur.key;
        infoKey = key;
        if (i instanceof Data.Title) {
            final Data.Title t = (Data.Title) i;
            Data.Ficha f = Data.FICHAS.get(t.key());
            paintTitle(t, f);
            bgTitle(t);
            if (f == null) ui.postDelayed(() -> { if (key.equals(infoKey)) ficha(t, x -> { if (key.equals(infoKey) && !heroMode()) paintTitle(t, x); }); }, 350);
            return;
        }
        LinearLayout box = infoBox();
        if (i instanceof Sports.Match) {
            Sports.Match m = (Sports.Match) i;
            Sports.Sides s = Sports.sides(m);
            k.add(box, title(Sports.score(m), (s.a.name + s.b.name).length() > (m.pre() ? 20 : 13) ? 82 : 104, 1), 0);
            LinearLayout me = k.add(box, k.hbox(), 18, -2, 44, 0);
            k.add(me, k.pill(Sports.status(m), 24, m.live() ? Kit.LIVE : 0x29FFFFFF), 0);
            k.add(me, k.text(m.league, 26, 0xFFDFE4EC, k.b5), 22);
            if (!m.venue.isEmpty()) k.add(me, k.text(m.venue, 26, 0xFFDFE4EC, k.b5), 22);
            StringBuilder st = new StringBuilder();
            for (Sports.Team t : new Sports.Team[]{s.a, s.b}) if (t.star != null)
                st.append(st.length() > 0 ? " e " : "Destaques: ").append(t.star.n).append(" com ").append(t.star.v).append(m.pre() ? " pontos por jogo" : " pontos");
            if (st.length() > 0) over(box, st + ".", 2);
            bgGame(m);
        } else if (i instanceof Data.News) {
            Data.News n = (Data.News) i;
            k.add(box, title(n.t, n.t.length() > 90 ? 52 : 62, 3), 0, 1000, -2, 0);
            LinearLayout me = k.add(box, k.hbox(), 18, -2, 44, 0);
            k.add(me, k.g1(), 0);
            k.add(me, k.text(n.by(), 26, 0xFFDFE4EC, k.b5), 22);
            if (!n.s.isEmpty()) over(box, n.s, 2);
            bgNews(n);
        } else if (i instanceof String[]) {   // aviso de chuva
            String[] d = (String[]) i;
            k.add(box, title(d[0], 104, 1), 0);
            over(box, d[1], 2);
            bgPlain();
        }
    }
    LinearLayout infoBox() {
        info.removeAllViews();
        LinearLayout b = k.vbox();
        info.addView(b, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        return b;
    }
    TextView title(String s, float size, int max) {
        TextView t = k.shadow(Kit.lines(k.text(s, size, Kit.TEXT, k.c7), max));
        t.setLineSpacing(0, size > 70 ? .84f : .9f);
        return t;
    }
    void over(LinearLayout box, String s, int max) {
        TextView t = k.shadow(Kit.lines(k.text(s, 27, 0xFFE4E8EF, k.b5), max));
        t.setLineSpacing(0, 1.16f);
        k.add(box, t, 12, 860, -2, 0);
    }

    /** Logo oficial do filme no lugar do texto; se não houver logo, o nome. */
    void titleArt(LinearLayout box, Data.Title t, Data.Ficha f) {
        int n = t.title.length();
        final TextView h = title(t.title, n > 46 ? 64 : n > 22 ? 82 : 104, 2);
        k.add(box, h, 0, 1000, -2, 0);
        if (f == null || f.logo == null) return;
        final float r = (float) Math.max(.5, f.ratio), w = Math.min(620, 168 * r), hh = w / r;
        Img.get(Data.IMG + "w500" + f.logo, 500, (int) (500 / r), true, b -> {
            ViewGroup p = (ViewGroup) h.getParent();
            if (b == null || p == null) return;
            ImageView iv = k.image(ImageView.ScaleType.FIT_CENTER);
            iv.setImageBitmap(b);
            iv.setContentDescription(t.title);
            int at = p.indexOfChild(h);
            p.removeView(h);
            p.addView(iv, at, new LinearLayout.LayoutParams(k.px(w), k.px(hh)));
        });
    }

    void paintTitle(Data.Title t, Data.Ficha f) {
        LinearLayout box = infoBox();
        titleArt(box, t, f);
        int place = topPlace(t);
        LinearLayout m = k.add(box, cards.meta(t, f, inCinema(t) ? "Nos cinemas" : place > 0 ? place + "º na semana" : ""), 18, -2, 44, 0);
        if (f != null && !f.provs.isEmpty()) k.add(m, cards.provider(f.provs.get(0), 44), 22);
        over(box, t.overview.isEmpty() ? "Sem sinopse em português." : t.overview, 2);
    }

    interface FichaGot { void done(Data.Ficha f); }
    void ficha(final Data.Title t, final FichaGot cb) {
        Data.Ficha had = Data.FICHAS.get(t.key());
        if (had != null) { cb.done(had); return; }
        io.execute(() -> { final Data.Ficha f = Data.ficha(t); ui.post(() -> cb.done(f)); });
    }

    // ---------------------------------------------------------------- destaque

    int heroIdx;
    final Runnable rotateHero = new Runnable() {
        @Override public void run() {   // não troca enquanto a pessoa está nos botões (lendo)
            if (overs.isEmpty() && ambient == null && heroMode() && zone != HERO) { heroIdx++; renderHero(); }
            ui.postDelayed(this, 12_000);
        }
    };
    void restartHero() { ui.removeCallbacks(rotateHero); ui.postDelayed(rotateHero, 12_000); }

    boolean moviesOn() { return rowOn("trend") || rowOn("cine") || rowOn("list"); }
    List<Data.Title> heroPool() {
        List<Data.Title> l = new ArrayList<>();
        if (moviesOn()) for (Data.Title t : trending) if (t.backdrop != null && l.size() < 8) l.add(t);
        return l;
    }

    void renderHero() {
        List<Data.Title> pool = heroPool();
        if (pool.isEmpty()) {
            if ("hello".equals(infoKey)) return;
            infoKey = "hello";
            int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            k.add(infoBox(), title(h >= 5 && h < 12 ? "Bom dia" : h >= 12 && h < 18 ? "Boa tarde" : "Boa noite", 104, 1), 0);
            heroBtns.removeAllViews();
            bgPlain();
            return;
        }
        heroIdx = Math.floorMod(heroIdx, pool.size());
        final Data.Title t = pool.get(heroIdx);
        final Data.Ficha f = Data.FICHAS.get(t.key());
        final boolean rtv = installed(RTV);
        final String key = "hero:" + t.key() + (rtv ? "r" : ""), full = key + (f != null ? "+" : "");
        if (full.equals(infoKey)) return;
        infoKey = full;
        bgTitle(t);
        paintTitle(t, f);
        String keep = cur != null && cur.getParent() == heroBtns ? cur.key : null;
        heroBtns.removeAllViews();
        // "Assistir no RTV" é o botão principal do Lisinho: sempre o primeiro
        if (rtv) k.add(heroBtns, cards.rtvButton(t), 0);
        if (f != null && f.trailer != null) k.add(heroBtns, cards.button(rtv ? "tv" : "play", "Trailer", "b:tr", () -> openTrailer(f.trailer)), rtv ? 20 : 0);
        k.add(heroBtns, cards.button("info", "Detalhes", "b:de", () -> new Detail(this, t).show()), heroBtns.getChildCount() > 0 ? 20 : 0);
        k.add(heroBtns, cards.listButton(t), 20);
        for (int i = 0; i < pool.size(); i++) k.add(heroBtns, k.fill(k.round(i == heroIdx ? 0xFFFFFFFF : 0x52FFFFFF, 5)), i == 0 ? 38 : 10, i == heroIdx ? 30 : 10, 10, 0);
        if (keep != null) {
            cur = null;
            Card c = byKey(heroCards(), keep);
            mark(c != null ? c : heroCards().get(0));
        }
        if (f == null) ficha(t, x -> { if (key.equals(infoKey) && heroMode() && overs.isEmpty()) renderHero(); });
    }

    // ================================================================ filmes: listas

    List<Data.Title> top10() { return trending.subList(0, Math.min(10, trending.size())); }
    static boolean has(List<Data.Title> l, Data.Title t) { for (Data.Title x : l) if (x.key().equals(t.key())) return true; return false; }
    boolean inCinema(Data.Title t) { return has(cinema, t); }
    int topPlace(Data.Title t) { List<Data.Title> l = top10(); for (int i = 0; i < l.size(); i++) if (l.get(i).key().equals(t.key())) return i + 1; return 0; }
    /** "Nos cinemas" sem repetir o que já está no Top 10. */
    List<Data.Title> cinemaOnly() {
        List<Data.Title> l = new ArrayList<>();
        for (Data.Title t : cinema) if (!rowOn("trend") || !has(top10(), t)) l.add(t);
        return l;
    }

    boolean toggleList(Data.Title t) {
        List<Data.Title> l = new ArrayList<>();
        boolean had = has(myList, t);
        if (!had) l.add(t);
        for (Data.Title x : myList) if (!x.key().equals(t.key()) && l.size() < 60) l.add(x);
        myList = l;
        JSONArray a = new JSONArray();
        try { for (Data.Title x : l) a.put(x.json()); } catch (JSONException ignored) { }
        set("mylist", a.toString());
        say(had ? "Saiu da sua lista" : "Guardado na sua lista");
        renderMyList();
        return !had;
    }

    void renderMovies() {
        List<Card> a = new ArrayList<>(), b = new ArrayList<>();
        if (rowOn("trend")) { int n = 1; for (Data.Title t : top10()) a.add(cards.poster(t, n++)); }
        if (rowOn("cine")) for (Data.Title t : cinemaOnly()) b.add(cards.poster(t, 0));
        fill("trend", a, "", false);
        fill("cine", b, "", false);
        renderMyList();
        showInfoSoon();
        ui.removeCallbacks(warm);
        if (resumed) ui.postDelayed(warm, 4000);
    }

    // artes grandes baixadas antes, com calma: o pôster abre na hora já na primeira vez
    boolean warming;
    String warmed = "";
    final Runnable warm = this::warmArt;
    void warmArt() {
        final List<Data.Title> l = new ArrayList<>();
        if (rowOn("trend")) l.addAll(top10());
        for (Data.Title t : heroPool()) if (!has(l, t)) l.add(t);
        if (rowOn("cine")) for (Data.Title t : cinemaOnly()) if (!has(l, t)) l.add(t);
        if (rowOn("list")) for (Data.Title t : myList.subList(0, Math.min(10, myList.size()))) if (!has(l, t)) l.add(t);
        final List<String> logos = new ArrayList<>();   // escudos grandes que vão no fundo
        for (List<Sports.Match> g : java.util.Arrays.asList(nba, football))
            for (Sports.Match m : g.subList(0, Math.min(12, g.size()))) {
                Sports.Sides s = Sports.sides(m);
                for (Sports.Team t : new Sports.Team[]{s.a, s.b}) if (!t.logo.isEmpty()) logos.add(Sports.esp(t.logo, 400, 400));
            }
        StringBuilder b = new StringBuilder();
        for (Data.Title t : l) b.append(t.key()).append(' ');
        for (String u : logos) b.append(u.hashCode()).append(' ');
        final String key = b.toString();
        if (warming || key.isEmpty() || key.equals(warmed)) return;
        warming = true;
        Thread th = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            boolean ok = true;
            for (Data.Title t : l) {
                if (!resumed) { ok = false; break; }   // em outro app: não disputa a internet com o vídeo
                if (t.backdrop != null) ok &= Img.keep(Data.IMG + "w780" + t.backdrop);
            }
            for (String u : logos) {
                if (!resumed) { ok = false; break; }
                Img.keep(u);
            }
            for (Data.Title t : l) {
                if (!resumed) { ok = false; break; }
                ok &= Img.keep(Data.IMG + "w1280" + (t.backdrop != null ? t.backdrop : t.poster));
                Data.Ficha f = Data.ficha(t);
                if (f.failed) ok = false;
                else if (f.logo != null) ok &= Img.keep(Data.IMG + "w500" + f.logo);
            }
            final boolean done = ok;
            ui.post(() -> { warming = false; if (done) { warmed = key; ui.postDelayed(warm, 1000); } });   // se faltou algo, tenta de novo ao voltar
        }, "artes");
        th.setDaemon(true);
        th.start();
    }

    void renderMyList() {
        List<Card> l = new ArrayList<>();
        if (rowOn("list")) for (Data.Title t : myList) l.add(cards.poster(t, 0));
        fill("list", l, "", false);
    }

    void openTrailer(String key) {
        Uri u = Uri.parse("https://www.youtube.com/watch?v=" + key);
        for (String p : new String[]{YOUTUBE, "com.google.android.youtube.tv", null}) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (p != null) i.setPackage(p);
                startActivity(i);
                return;
            } catch (Exception ignored) { }
        }
        say("Não consegui abrir o trailer. O app do YouTube está instalado?");
    }

    // ================================================================ esportes, notícias e "Agora"

    void renderSports() {
        List<Card> f = new ArrayList<>(), n = new ArrayList<>();
        if (rowOn("foot")) for (Sports.Match m : football) f.add(cards.game(m, false));
        if (rowOn("nba")) for (Sports.Match m : nba) n.add(cards.game(m, false));
        int lf = Sports.liveCount(football), ln = Sports.liveCount(nba);
        fill("foot", f, lf > 0 ? lf + " ao vivo" : "", lf > 0);
        fill("nba", n, ln > 0 ? ln + " ao vivo" : "", ln > 0);
        renderNow();
        showInfoSoon();
    }

    void renderNews() {
        List<Card> l = new ArrayList<>();
        if (rowOn("news")) for (Data.News n : news) if (l.size() < 12) l.add(cards.news(n));
        String s = pref("newsSec", ""), name = "g1";
        for (String[] x : Data.SECTIONS) if (x[0].equals(s) && !s.isEmpty()) name = x[1];
        fill("news", l, name, false);
    }

    /** "Agora": seus times, jogos ao vivo, chuva chegando e as primeiras notícias. */
    void renderNow() {
        List<Card> l = new ArrayList<>();
        int live = 0;
        if (rowOn("now")) {
            long now = System.currentTimeMillis();
            List<Sports.Match> all = new ArrayList<>(), g = new ArrayList<>();
            if (rowOn("foot")) all.addAll(football);
            if (rowOn("nba")) all.addAll(nba);
            for (Sports.Match m : all) if (m.live() || (m.pre() && m.timed && m.time < now + (Sports.mine(m) ? 24 : 4) * HOUR)) g.add(m);
            Sports.sort(g);
            live = Sports.liveCount(g);
            for (Sports.Match m : g) if (l.size() < 5) l.add(cards.game(m, true));
            Data.Hour r = on("weather") ? Data.rainSoon(weather) : null;
            if (r != null) l.add(Math.min(1, l.size()), cards.rain(r));
            int n = 0;
            if (rowOn("news")) for (Data.News x : news) if (!x.img.isEmpty() && n++ < 4) l.add(cards.newsTile(x));
        }
        fill("now", l, live > 0 ? live + (live > 1 ? " jogos ao vivo" : " jogo ao vivo") : "", live > 0);
    }

    /** Segue ou deixa de seguir um time. true = passou a seguir. */
    boolean toggleTeam(Sports.Team t) {
        List<Sports.Team> l = new ArrayList<>();
        boolean had = Sports.isMine(t);
        for (Sports.Team x : Sports.my) if (!x.k.equals(t.k)) l.add(x);
        if (!had) {
            Sports.Team n = new Sports.Team();
            n.k = t.k; n.id = t.id; n.name = t.name; n.logo = t.logo; n.c = t.c; n.ca = t.ca;
            l.add(n);
        }
        Sports.my = l;
        JSONArray a = new JSONArray();
        try { for (Sports.Team x : l) a.put(x.json()); } catch (JSONException ignored) { }
        set("myteams", a.toString());
        setFootball();
        Sports.sort(nba);
        renderSports();
        if (!had) job("next", () -> { if (Sports.loadNext(store)) ui.post(this::setFootball); });
        return !had;
    }

    void setFootball() {
        football = Sports.football();
        watchMine(football);
        renderSports();
    }

    // ---------------------------------------------------------------- avisos dos times seguidos

    final Map<String, int[]> seen = new HashMap<>();
    final Map<String, String> seenState = new HashMap<>();
    final Set<String> warned = new HashSet<>();

    void watchMine(List<Sports.Match> l) {
        for (Sports.Match m : l) {
            int[] now = {m.home.score(), m.away.score()}, old = seen.put(m.id, now);
            String was = seenState.put(m.id, m.state);
            if (old == null || !Sports.mine(m) || !on("alerts")) continue;
            if ("pre".equals(was) && m.live()) notice(m, "Começou o jogo");
            else if (m.live() && !m.nba && (now[0] > old[0] || now[1] > old[1])) notice(m, "Gol do " + (now[0] > old[0] ? m.home : m.away).name);
            else if ("in".equals(was) && m.post()) notice(m, "Fim de jogo");
        }
    }
    void warnSoon() {
        if (!on("alerts")) return;
        List<Sports.Match> all = new ArrayList<>(football);
        all.addAll(nba);
        for (Sports.Match m : all) {
            long left = m.time - System.currentTimeMillis();
            if (!m.pre() || !m.timed || !Sports.mine(m) || left > 10 * MIN || left < 0 || !warned.add(m.id)) continue;
            notice(m, "Começa em " + Math.max(1, Math.round(left / (double) MIN)) + " min");
        }
    }
    void notice(Sports.Match m, String text) {
        if (!resumed) return;
        Sports.Sides s = Sports.sides(m);
        LinearLayout b = k.hbox();
        b.setBackground(k.round(0xFF1B2536, 18));
        b.setPadding(k.px(28), k.px(16), k.px(28), k.px(16));
        k.add(b, cards.logo(s.a, 120), 0, 72, 72, 0);
        LinearLayout t = k.add(b, k.vbox(), 28);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        k.add(t, k.text(text, 32, Kit.TEXT, k.b6), 0);
        k.add(t, k.text(Sports.score(m), 26, Kit.TEXT, k.b5), 2);
        k.add(b, cards.logo(s.b, 120), 28, 72, 72, 0);
        notice.removeAllViews();
        notice.addView(b);
        ui.removeCallbacks(hideNotice);
        ui.postDelayed(hideNotice, 9000);
    }

    // ================================================================ clima no topo

    void renderWeather() {
        boolean show = on("weather") && weather != null;
        weatherBox.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) { if (zone == WEATHER && overs.isEmpty()) goHome(true); return; }
        weatherBox.removeAllViews();
        JSONObject c = weather.optJSONObject("current"), d = weather.optJSONObject("daily");
        LinearLayout b = k.hbox();
        b.setPadding(k.px(20), 0, k.px(20), 0);
        k.add(b, k.wicon(Data.iconName(c.optInt("weather_code"), c.optInt("is_day", 1) == 1), 60), 0);
        k.add(b, k.text(Math.round(c.optDouble("temperature_2m")) + "°", 52, Kit.TEXT, k.c6), 14);
        LinearLayout s = k.add(b, k.vbox(), 18);
        k.add(s, k.text(weather.optString("_city"), 24, Kit.TEXT, k.b5), 0);
        JSONArray mx = d.optJSONArray("temperature_2m_max"), mn = d.optJSONArray("temperature_2m_min");
        if (mx != null && mx.length() > 1) k.add(s, k.text("Amanhã " + Math.round(mx.optDouble(1)) + "° e " + Math.round(mn.optDouble(1)) + "°", 24, Kit.SOFT, k.b5), 1);
        weatherBox.addView(b, new FrameLayout.LayoutParams(-2, -1));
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

    List<App> visibleApps() {
        Set<String> hidden = names("hidden");
        List<App> l = new ArrayList<>();
        for (App a : apps) if (!hidden.contains(a.pkg)) l.add(a);
        return l;
    }

    /** "Seus apps": a lista que a pessoa montou; se ainda não montou, os fixados e os mais usados. */
    List<App> favs() {
        List<App> visible = visibleApps(), l = new ArrayList<>();
        if (prefs.contains("favlist")) {
            for (String p : list("favlist")) for (App a : visible) if (a.pkg.equals(p)) l.add(a);
            return l;
        }
        final Set<String> pinned = names("pinned");
        for (App a : visible) if (pinned.contains(a.pkg) || prefs.getInt("c_" + a.pkg, 0) > 0) l.add(a);
        Collections.sort(l, (x, y) -> {
            boolean px = pinned.contains(x.pkg), py = pinned.contains(y.pkg);
            return px != py ? (px ? -1 : 1) : prefs.getInt("c_" + y.pkg, 0) - prefs.getInt("c_" + x.pkg, 0);
        });
        for (App a : visible) if (l.size() < 8 && !a.system && !l.contains(a)) l.add(a);
        return l.size() > 10 ? new ArrayList<>(l.subList(0, 10)) : l;
    }
    void setFavs(List<App> l) {
        List<String> p = new ArrayList<>();
        for (App a : l) p.add(a.pkg);
        setList("favlist", p);
        renderApps();
    }
    void toggleHidden(String pkg) {
        Set<String> s = names("hidden");
        if (!s.remove(pkg)) s.add(pkg);
        prefs.edit().putStringSet("hidden", s).apply();
        renderApps();
    }

    String appsShown;
    /** Ordem e visibilidade do que está na tela: se nada mudou, voltar de um app não remonta as fileiras. */
    String appsKey() {
        StringBuilder s = new StringBuilder().append(rowOn("apps")).append(rowOn("all"));
        for (App a : favs()) s.append(' ').append(a.pkg);
        s.append('|');
        for (App a : visibleApps()) s.append(' ').append(a.pkg);
        return s.toString();
    }
    void renderAppsIfChanged() { if (!appsKey().equals(appsShown)) renderApps(); }

    void renderApps() {
        appsShown = appsKey();
        List<Card> f = new ArrayList<>(), all = new ArrayList<>();
        if (rowOn("apps")) for (App a : favs()) f.add(cards.app(a, 286, 161, "app:"));
        if (rowOn("all")) for (App a : visibleApps()) all.add(cards.app(a, 226, 127, "all:"));
        fill("apps", f, "", false);
        fill("all", all, "", false);
    }

    Boolean guardWas;   // o serviço da tela inicial estava ligado quando as opções foram montadas?
    void renderOpts() {
        guardWas = guardOn();
        List<Card> l = new ArrayList<>();
        l.add(cards.button("gear", "Ajustes", "o:aj", () -> new Ajustes(this).main()));
        if (!guardWas) l.add(cards.button("home", "Ativar como tela inicial", "o:gu", this::showGuardHelp));
        l.add(cards.button("bolt", "Liberar memória", "o:me", this::freeMemory));
        l.add(cards.button("tv", "Tela da Amazon", "o:am", () -> {
            HomeGuard.allowAmazonHome(this);
            open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(HomeGuard.AMAZON_HOME));
        }));
        l.add(cards.button("grid", "Configurações do Fire TV", "o:co", () -> open(new Intent(Settings.ACTION_SETTINGS))));
        fill("opts", l, "RAM livre: " + freeMb() + " MB", false);
    }

    boolean installed(String pkg) { for (App a : apps) if (a.pkg.equals(pkg)) return true; return false; }

    void launch(App a) { launch(a, null); }
    void launch(App a, String ask) {
        prefs.edit().putInt("c_" + a.pkg, prefs.getInt("c_" + a.pkg, 0) + 1).apply();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(a.category).setComponent(new ComponentName(a.pkg, a.cls))
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (ask != null) i.putExtra("rtv.abrir", ask);
        open(i);
    }
    void open(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { say("Não foi possível abrir."); }
    }

    /** RTV antigo, que só abre no começo: a dica do que procurar ("Duna: Parte Três" vira "Duna"). */
    static String rtvHint(Data.Title t) {
        String q = t.title.split(":|\\s[–-]\\s|\\(")[0].trim();
        return "No RTV: " + ("tv".equals(t.type) ? "Séries" : "Filmes") + ", depois Buscar, e digite \"" + (q.length() < 2 ? t.title : q) + "\"";
    }
    /** O RTV instalado sabe abrir direto a página de um título? (ele avisa isso no próprio manifesto) */
    boolean rtvDirect() {
        try {
            Bundle m = getPackageManager().getApplicationInfo(RTV, PackageManager.GET_META_DATA).metaData;
            return m != null && m.getInt("rtv.abrir") > 0;
        } catch (Exception e) { return false; }
    }
    /** Abre o RTV já na página do filme ou da série; quem procura na lista da pessoa é o RTV. */
    void openInRtv(Data.Title t) {
        boolean direct = rtvDirect();
        String ask = "";
        try {
            ask = new JSONObject().put("q", System.currentTimeMillis()).put("tipo", "tv".equals(t.type) ? "serie" : "filme").put("nome", t.title)
                    .put("original", t.original).put("ano", t.year).put("tmdb", t.id).put("capa", t.poster).toString();
        } catch (JSONException ignored) { }
        closeAll();
        for (App a : apps) if (a.pkg.equals(RTV)) { launch(a, direct ? ask : null); break; }
        if (direct) return;
        final String msg = rtvHint(t);
        Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show();   // aparece por cima do RTV
        ui.postDelayed(() -> Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show(), 3600);
    }

    static String norm(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("[^a-z0-9]", "").replace("plus", "").replace("amazon", "");
    }
    /** Liga o nome do streaming (TMDB) a um app instalado, ex.: "Amazon Prime Video" -> Prime Video. */
    App appFor(Data.Provider p) {
        for (String n : new String[]{p.name, p.via}) {
            String np = norm(n);
            if (np.length() < 3) continue;
            for (App a : apps) { String na = norm(a.label); if (na.length() >= 3 && (na.contains(np) || np.contains(na))) return a; }
        }
        return null;
    }

    // ================================================================ dados: cache + atualização

    interface Job { void run() throws Exception; }

    /** Executa uma busca em segundo plano, sem duplicar a mesma busca. */
    void job(final String name, final Job j) {
        if (!inflight.add(name)) return;
        io.execute(() -> {
            try { j.run(); }
            catch (Exception ignored) { /* sem internet ou fonte fora do ar: tenta na próxima atualização */ }
            finally { inflight.remove(name); }
        });
    }

    /** Mostra na hora o que já está salvo no aparelho; depois atualiza pela internet. */
    void loadCached() {
        io.execute(() -> {
            Sports.fromCache(store);
            JSONObject w = null;
            List<Data.Title> t = new ArrayList<>(), c = new ArrayList<>();
            List<Data.News> n = new ArrayList<>();
            try { w = new JSONObject(store.read("weather2")); } catch (Exception ignored) { }
            try { t = Data.parseTitles(store.read("trending"), "movie"); } catch (Exception ignored) { }
            try { c = Data.parseTitles(store.read("cinema"), "movie"); } catch (Exception ignored) { }
            try { n = Data.readNews(store.read("news2")); } catch (Exception ignored) { }
            final List<Sports.Match> b = Sports.merge(14, 48, Sports.read(store.read("nba2")));
            final JSONObject fw = w;
            final List<Data.Title> ft = t, fc = c;
            final List<Data.News> fn = n;
            ui.post(() -> {
                if (weather == null) weather = fw;
                if (trending.isEmpty()) trending = ft;
                if (cinema.isEmpty()) cinema = fc;
                if (news.isEmpty()) news = fn;
                if (nba.isEmpty()) nba = b;
                renderWeather();
                renderMovies();
                renderNews();
                setFootball();
                if (resumed) refresh(false);   // agora sabe se há jogo ao vivo e não fica com o placar antigo
            });
        });
    }

    boolean due(String key, String file, long ttl, boolean force) {
        Long at = tried.get(key);
        long now = System.currentTimeMillis();
        if (!force && (store.age(file) < ttl || (at != null && now - at < 110_000L))) return false;
        tried.put(key, now);
        return true;
    }

    void refresh(final boolean force) {
        if (on("weather") && due("weather", "weather2", 30 * MIN, force)) loadWeather();
        if (moviesOn()) {
            if (due("trending", "trending", 6 * HOUR, force)) job("trending", () -> {
                final List<Data.Title> t = Data.parseTitles(Data.fetchTrending(store), "movie");
                ui.post(() -> { trending = t; renderMovies(); });
            });
            if (due("cinema", "cinema", 6 * HOUR, force)) job("cinema", () -> {
                final List<Data.Title> t = Data.parseTitles(Data.fetchCinema(store), "movie");
                ui.post(() -> { cinema = t; renderMovies(); });
            });
        }
        if (rowOn("foot") && due("football", "footNow", Sports.liveOrSoon(football) ? 2 * MIN : 15 * MIN, force)) job("football", () -> {
            Sports.loadFootball(store);
            ui.post(this::setFootball);
            if (force || store.age("footDays") > 3 * HOUR) { Sports.loadFootDays(store); ui.post(this::setFootball); }
            if (Sports.loadNext(store)) ui.post(this::setFootball);
        });
        if (rowOn("nba") && due("nba", "nba2", Sports.liveOrSoon(nba) ? 2 * MIN : 15 * MIN, force)) job("nba", () -> {
            final List<Sports.Match> m = Sports.loadNba(store);
            ui.post(() -> { nba = m; watchMine(m); renderSports(); });
        });
        if (rowOn("news") && due("news", "news2", 20 * MIN, force)) loadNews();
    }
    void loadWeather() { loadWeather(null); }
    void loadWeather(final Runnable failed) {
        job(failed == null ? "weather" : "city", () -> {
            try {
                final JSONObject w = new JSONObject(Data.fetchWeather(store, pref("city", "")));
                ui.post(() -> { weather = w; renderWeather(); renderNow(); });
            } catch (Exception e) { if (failed != null) ui.post(failed); }
        });
    }
    void loadNews() {
        job("news", () -> {
            final List<Data.News> n = Data.fetchNews(store, pref("newsSec", ""));
            ui.post(() -> { news = n; renderNews(); renderNow(); });
        });
    }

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

    /** Na primeira vez (e a cada abertura, até a pessoa dizer "não mostrar mais"), explica como ativar. */
    final Runnable askGuard = () -> {
        if (guardAsked || guardOn() || prefs.getBoolean("guard_never", false) || isFinishing() || !overs.isEmpty()) return;
        guardAsked = true;
        showGuardHelp();
    };

    void showGuardHelp() {
        if (guardDlg != null && guardDlg.isShowing()) return;
        if (guardOn()) {
            say("Já está ativo: o botão Home abre o Lisinho Fire.");
            renderOpts();
            return;
        }
        TextView msg = k.text("O Fire TV não deixa trocar a tela inicial direto. Para o botão Home abrir o Lisinho Fire, "
                + "ligue o serviço \"Lisinho Fire - tela inicial\" na acessibilidade (é só uma vez):\n\n"
                + "1.  Aperte \"Abrir acessibilidade\" abaixo\n"
                + "2.  Escolha \"Lisinho Fire - tela inicial\"\n"
                + "3.  Ligue e confirme\n\n"
                + "Se ele não aparecer na lista, ative pelo computador com o script instalar.ps1 do projeto "
                + "(github.com/littlerogger/lisinho-tv) ou com o comando ADB:\n"
                + "adb shell settings put secure enabled_accessibility_services " + GUARD + "\n"
                + "adb shell settings put secure accessibility_enabled 1", 24, Kit.TEXT, k.b5);
        msg.setLineSpacing(0, 1.15f);
        msg.setPadding(k.px(42), k.px(20), k.px(42), k.px(10));
        ScrollView sv = new ScrollView(this);
        sv.addView(msg);
        guardDlg = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Usar como tela inicial")
                .setView(sv)
                .setPositiveButton("Abrir acessibilidade", (d, w) -> openAccessibility())
                .setNegativeButton("Agora não", null)
                .setNeutralButton("Não mostrar mais", (d, w) -> {
                    set("guard_never", true);
                    say("Dá para ativar depois em Opções, no fim da tela.", 6000);
                })
                .show();
    }

    void openAccessibility() {
        for (Intent i : new Intent[]{new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), new Intent(Settings.ACTION_SETTINGS)}) {
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) { }
        }
        say("Não deu para abrir as configurações. Use o script instalar.ps1 no computador.", 6000);
    }

    // ================================================================ atualização pelo GitHub

    AlertDialog updDlg;

    /** Procura uma versão nova na última Release. manual = veio do botão (avisa mesmo sem novidade). */
    void checkUpdate(final boolean manual) {
        if (!inflight.add("update")) return;
        prefs.edit().putLong("upd_check", System.currentTimeMillis()).apply();
        if (manual) say("Procurando atualização…");
        io.execute(() -> {
            try {
                final Updater.Release r = Updater.latest();
                final String cur = Updater.current(this);
                ui.post(() -> {
                    boolean newer = r != null && Updater.compare(r.version, cur) > 0;
                    if (!newer) {
                        if (manual) say("Você já tem a versão mais nova (" + cur + ").");
                        return;
                    }
                    if (!manual && r.version.equals(pref("upd_skip", ""))) return;
                    offerUpdate(r, cur);
                });
            } catch (Exception e) {
                if (manual) ui.post(() -> say("Não deu para procurar agora. Confira a internet."));
            } finally {
                inflight.remove("update");
            }
        });
    }

    void offerUpdate(final Updater.Release r, String cur) {
        if ((updDlg != null && updDlg.isShowing()) || isFinishing()) return;
        closeAmbient();
        String notes = r.notes.replaceAll("[*#`>]", "").trim();
        if (notes.length() > 500) notes = notes.substring(0, 500) + "…";
        updDlg = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Atualização do Lisinho Fire")
                .setMessage("Versão " + r.version + " disponível (você tem a " + cur + ")."
                        + (notes.isEmpty() ? "" : "\n\n" + notes)
                        + "\n\nAo atualizar, o Fire TV pede uma confirmação: escolha Instalar.")
                .setPositiveButton("Atualizar agora", (d, w) -> {
                    say("Baixando a versão " + r.version + "…", 8000);
                    io.execute(() -> {
                        try { Updater.install(getApplicationContext(), r); }
                        catch (Exception e) { ui.post(() -> say("Não deu para baixar a atualização.")); }
                    });
                })
                .setNegativeButton("Depois", null)
                .setNeutralButton("Pular esta versão", (d, w) -> set("upd_skip", r.version))
                .show();
    }

    // ================================================================ memória

    long freeMb() {
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);
        return mi.availMem / (1024 * 1024);
    }

    void freeMemory() {
        final long before = freeMb();
        final ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        for (ApplicationInfo ai : getPackageManager().getInstalledApplications(0))
            if (!ai.packageName.equals(getPackageName())) am.killBackgroundProcesses(ai.packageName);
        System.gc();
        ui.postDelayed(() -> {
            long now = freeMb();
            R.get("opts").sub("RAM livre: " + now + " MB", false);
            say("Memória liberada: " + Math.max(0, now - before) + " MB (livre: " + now + " MB)");
        }, 900);
    }
}
