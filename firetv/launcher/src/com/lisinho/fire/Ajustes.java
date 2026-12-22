package com.lisinho.fire;

import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Ajustes em um painel lateral, com a tela inicial visível atrás. */
final class Ajustes {
    final MainActivity a;
    final Kit k;

    Ajustes(MainActivity a) { this.a = a; k = a.k; }

    interface Page { void build(Panel p); }

    /** Uma página do painel. Refaz a lista depois de cada mudança. */
    final class Panel extends Over {
        final String title;
        final Page page;
        FrameLayout view;
        LinearLayout list;
        TextView help;
        int y;

        Panel(String title, Page page) { super(Ajustes.this.a); this.title = title; this.page = page; panel = true; }

        @Override void build() {
            el.setBackground(new Kit.Grad(0, new int[]{0x8005070C, 0xF005070C}, new float[]{0, .7f}));
            FrameLayout box = k.atRight(el, k.frame(), 0, 0, 720, -1);
            box.setBackgroundColor(0xFF131A27);
            LinearLayout v = k.vbox();
            v.setClipChildren(true);   // a lista não passa por cima do título nem da dica
            k.add(v, k.text(title, 60, Kit.TEXT, k.c6), 54);
            ((LinearLayout.LayoutParams) v.getChildAt(0).getLayoutParams()).leftMargin = k.px(68);
            view = new FrameLayout(a) {
                @Override protected void measureChildWithMargins(View c, int ws, int wu, int hs, int hu) {   // a lista pode ser maior que a tela
                    super.measureChildWithMargins(c, ws, wu, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), 0);
                }
            };
            view.setPadding(k.px(40), 0, k.px(40), 0);
            view.setClipToPadding(false);
            view.setClipChildren(false);
            list = k.vbox();
            view.addView(list, new FrameLayout.LayoutParams(-1, -2));
            k.add(v, view, 18, -1, 0, 1);
            help = k.text("", 24, Kit.SOFT, k.b5);
            help.setPadding(k.px(68), k.px(20), k.px(68), k.px(40));
            help.setVisibility(View.GONE);
            k.add(v, help, 0, -1, -2, 0);
            box.addView(v, new FrameLayout.LayoutParams(-1, -1));
            page.build(this);
            if (a.overs.size() == 1) { box.setTranslationX(k.px(120)); box.animate().translationX(0).setDuration(220).start(); }
        }
        void help(String s) { help.setText(s); help.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }
        void sec(String s) { text(s, 22, 8); }
        void note(String s) { text(s, 20, 20); }
        private void text(String s, float top, float bottom) {
            TextView t = k.text(s, 24, Kit.MUTED, k.b5);
            t.setPadding(k.px(28), k.px(top), k.px(28), k.px(bottom));
            k.add(list, t, 0, -1, -2, 0);
        }
        Card row(Object icon, String label, Object value, Runnable act) {
            Card c = new Card(k, Card.LINE, 14);
            c.key = label;
            c.act = act;
            LinearLayout r = k.hbox();
            r.setPadding(k.px(28), 0, k.px(28), 0);
            if (icon instanceof String) k.add(r, k.icon((String) icon, 34, Kit.MUTED), 0);
            else if (icon != null) k.add(r, (View) icon, 0, 48, 48, 0);
            k.add(r, Kit.lines(k.text(label, 28, Kit.TEXT, k.b6), 1), icon == null ? 0 : 22, 0, -2, 1);
            if (value instanceof String) k.add(r, k.text((String) value, 25, Kit.MUTED, k.b5), 20);
            else if (value instanceof Boolean) k.add(r, new Switch((Boolean) value), 20, 60, 34, 0);
            c.addView(r, new FrameLayout.LayoutParams(-1, k.px(76)));
            k.add(list, c, 0, -1, 76, 0);
            return c;
        }
        List<Card> all() { List<Card> l = new ArrayList<>(); MainActivity.collect(list, l); return l; }

        void redraw() { redraw(Math.max(0, all().indexOf(last))); }
        void redraw(int i) {
            list.removeAllViews();
            a.cur = null;
            page.build(this);
            List<Card> l = all();
            if (l.isEmpty()) return;
            final Card c = l.get(Math.min(i, l.size() - 1));
            int w = View.MeasureSpec.makeMeasureSpec(k.px(640), View.MeasureSpec.EXACTLY);
            list.measure(w, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            list.layout(list.getLeft(), list.getTop(), list.getLeft() + list.getMeasuredWidth(), list.getTop() + list.getMeasuredHeight());
            focus(c);
        }
        @Override void onFocus(Card c) {
            int h = view.getHeight(), t = c.getTop(), b = c.getBottom();
            if (h == 0) return;
            if (t - y < k.px(60)) y = Math.max(0, t - k.px(60));
            if (b - y > h - k.px(20)) y = b - h + k.px(20);
            if (!all().isEmpty() && c == all().get(0)) y = 0;
            list.setTranslationY(-y);
        }
        @Override void back() { redraw(); }   // voltou da página seguinte: mostra os valores novos

        // página de ordem: OK pega e solta, ▲▼ movem, ◀▶ mostram ou escondem
        List<Item> items;
        int held = -1;
        Runnable changed;
        @Override boolean onKey(int c) {
            if (items == null) return false;
            int i = all().indexOf(a.cur);
            if (i < 0) return false;
            if (c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_DPAD_RIGHT) {
                items.get(i).on = !items.get(i).on;
                changed.run();
                redraw(i);
                return true;
            }
            if (held < 0 || (c != KeyEvent.KEYCODE_DPAD_UP && c != KeyEvent.KEYCODE_DPAD_DOWN)) return false;
            int n = i + (c == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
            if (n < 0 || n >= items.size()) return true;
            Item t = items.get(i);
            items.set(i, items.get(n));
            items.set(n, t);
            held = n;
            changed.run();
            redraw(n);
            return true;
        }
        @Override boolean onBack() {
            if (held < 0) return false;
            held = -1;
            redraw();
            return true;
        }
    }

    /** Interruptor desenhado. */
    final class Switch extends View {
        final boolean on;
        final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        Switch(boolean on) { super(a); this.on = on; }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float h = getHeight(), w = getWidth(), g = k.px(4);
            p.setColor(on ? 0xFF22A565 : 0xFF3A465B);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(on ? 0xFFFFFFFF : 0xFFDFE4EC);
            c.drawCircle(on ? w - h / 2 : h / 2, h / 2, h / 2 - g, p);
        }
    }

    static final class Item { String id, name; Object icon; boolean on; Item(String id, String name, Object icon, boolean on) { this.id = id; this.name = name; this.icon = icon; this.on = on; } }

    private void openOrder(String title, final List<Item> items, Runnable changed) {
        Panel p = new Panel(title, x -> {
            for (int i = 0; i < items.size(); i++) {
                final int at = i;
                Item it = items.get(i);
                Object icon = it.icon instanceof android.graphics.drawable.Drawable ? picture((android.graphics.drawable.Drawable) it.icon) : it.icon;
                Card c = x.row(icon, it.name, it.on, () -> { x.held = x.held == at ? -1 : at; x.redraw(at); });
                if (!it.on) ((LinearLayout) c.getChildAt(0)).getChildAt(1).setAlpha(.5f);
                if (x.held == i) c.markColor = Kit.GOLD;
            }
            x.help(x.held < 0 ? "OK pega para mudar de lugar. Setas para os lados mostram ou escondem." : "Cima e baixo mudam de lugar. OK solta.");
        });
        p.items = items;
        p.changed = changed;
        p.show();
    }
    ImageView picture(android.graphics.drawable.Drawable d) {
        ImageView v = k.image(ImageView.ScaleType.CENTER_CROP);
        v.setImageDrawable(d);
        v.setBackground(k.round(Kit.TILE, 10));
        v.setClipToOutline(true);
        return v;
    }

    // ================================================================ páginas

    static final String[][] IDLE = {{"2", "Depois de 2 min"}, {"4", "Depois de 4 min"}, {"10", "Depois de 10 min"}, {"0", "Desligado"}};
    static String label(String[][] l, String v) { for (String[] x : l) if (x[0].equals(v)) return x[1]; return l[0][1]; }

    void main() {
        new Panel("Ajustes", p -> {
            int n = 0, t = Sports.my.size();
            for (String id : a.rowOrder()) if (a.rowOn(id)) n++;
            p.sec("Tela inicial");
            p.row("rows", "Fileiras", n + " na tela", this::rowsPage);
            p.row("grid", "Seus apps", a.favs().size() + " na tela", this::appsPage);
            p.row("eye", "Apps ocultos", String.valueOf(hiddenApps().size()), this::hiddenPage);
            p.row("star", "Meus times", t == 0 ? "Escolher" : t + (t > 1 ? " escolhidos" : " escolhido"), this::teamsPage);
            p.row("ball", "Avisar quando meu time jogar", a.on("alerts"), () -> { a.set("show_alerts", !a.on("alerts")); p.redraw(); });
            p.row("news", "Notícias", label(Data.SECTIONS, a.pref("newsSec", "")), this::newsPage);
            p.sec("Descanso de tela");
            p.row("moonui", "Modo ambiente", label(IDLE, a.pref("idle", "4")), () -> {
                int i = 0;
                for (int j = 0; j < IDLE.length; j++) if (IDLE[j][0].equals(a.pref("idle", "4"))) i = j;
                a.set("idle", IDLE[(i + 1) % IDLE.length][0]);
                p.redraw();
            });
            p.row("play", "Ver agora", null, () -> { a.closeAll(); a.openAmbient(); });
            p.sec("Aparelho");
            p.row("home", "Clima no topo", a.on("weather"), () -> {
                a.set("show_weather", !a.on("weather"));
                a.renderWeather();
                a.renderNow();
                if (a.on("weather")) a.loadWeather();
                p.redraw();
            });
            String city = a.pref("city", "");
            p.row("pin", "Cidade do clima", city.isEmpty() ? "Automática" : city, this::cityPage);
            p.row("refresh", "Atualizar tudo", null, () -> { a.closeAll(); a.say("Atualizando…"); a.refresh(true); });
            p.row("bolt", "Procurar atualização", null, () -> a.checkUpdate(true));
            p.row("info", "Sobre e créditos", "Versão " + Updater.current(a), () -> new About(a).show());
        }).show();
    }

    void rowsPage() {
        final List<Item> l = new ArrayList<>();
        for (String id : a.rowOrder()) for (String[] r : MainActivity.ROWS) if (r[0].equals(id)) l.add(new Item(id, r[1], r[2], a.rowOn(id)));
        openOrder("Fileiras", l, () -> {
            List<String> o = new ArrayList<>();
            for (Item i : l) { o.add(i.id); a.set("row_" + i.id, i.on); }
            a.setList("roworder", o);
            a.orderRows();
            a.renderApps();
            a.renderMovies();
            a.renderSports();
            a.renderNews();
            a.refresh(false);
        });
    }

    void appsPage() {
        final List<Item> l = new ArrayList<>();
        List<MainActivity.App> f = a.favs();
        for (MainActivity.App x : f) l.add(new Item(x.pkg, x.label, x.img, true));
        for (MainActivity.App x : a.visibleApps()) if (!f.contains(x)) l.add(new Item(x.pkg, x.label, x.img, false));
        openOrder("Seus apps", l, () -> {
            List<MainActivity.App> n = new ArrayList<>();
            for (Item i : l) if (i.on) for (MainActivity.App x : a.apps) if (x.pkg.equals(i.id)) n.add(x);
            a.setFavs(n);
        });
    }

    List<MainActivity.App> hiddenApps() {
        Set<String> h = a.names("hidden");
        List<MainActivity.App> l = new ArrayList<>();
        for (MainActivity.App x : a.apps) if (h.contains(x.pkg)) l.add(x);
        return l;
    }
    void hiddenPage() {
        final List<MainActivity.App> l = hiddenApps();
        if (l.isEmpty()) { a.say("Nenhum app oculto. Para esconder um, segure OK em cima dele."); return; }
        new Panel("Apps ocultos", p -> {
            for (final MainActivity.App x : l) p.row(picture(x.img), x.label, a.names("hidden").contains(x.pkg) ? "Mostrar" : "Voltou", () -> { a.toggleHidden(x.pkg); p.redraw(); });
        }).show();
    }

    /** Segurar OK (ou o botão ☰) em cima de um app. */
    void appMenu(final MainActivity.App x) {
        final List<MainActivity.App> f = a.favs();
        final boolean in = f.contains(x);
        new Panel(x.label, p -> {
            p.row(in ? "check" : "plus", in ? "Tirar de \"Seus apps\"" : "Colocar em \"Seus apps\"", null, () -> {
                if (in) f.remove(x); else f.add(x);
                a.closeOver();
                a.setFavs(f);
            });
            p.row("rows", "Mudar a ordem dos apps", null, this::appsPage);
            p.row("eye", "Ocultar da tela inicial", null, () -> { a.closeOver(); a.toggleHidden(x.pkg); a.say(x.label + " foi escondido. Dá para voltar em Ajustes, Apps ocultos."); });
            p.row("info", "Informações do app", null, () -> { a.closeOver(); a.open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + x.pkg))); });
            if (!x.system) p.row("back", "Desinstalar", null, () -> { a.closeOver(); a.open(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + x.pkg))); });
        }).show();
    }

    void teamsPage() {
        new Panel("Meus times", p -> {
            if (!Sports.my.isEmpty()) p.sec("Você segue");
            for (final Sports.Team t : Sports.my) p.row(a.cards.logo(t, 80), t.name, true, () -> { a.toggleTeam(t); p.redraw(); });
            p.sec("Adicionar");
            p.row("ball", "Brasileirão Série A", null, () -> teamList("Série A", Teams.SERIE_A, false));
            p.row("ball", "Brasileirão Série B", null, () -> teamList("Série B", Teams.SERIE_B, false));
            p.row("basket", "NBA", null, () -> teamList("NBA", Teams.NBA, true));
            p.note("Para seguir um time de fora do Brasil, abra um jogo dele na fileira Futebol e escolha Seguir.");
        }).show();
    }
    void teamList(String title, String[][] list, final boolean nba) {
        final String[][] l = list.clone();
        final java.text.Collator co = java.text.Collator.getInstance(a.ptBR);
        Arrays.sort(l, (x, y) -> co.compare(x[1], y[1]));
        new Panel(title, p -> {
            for (String[] d : l) {
                final Sports.Team t = new Sports.Team();
                t.k = (nba ? "n" : "f") + d[0]; t.id = d[0]; t.name = d[1]; t.c = d[3]; t.ca = d[4];
                t.logo = "https://a.espncdn.com/i/teamlogos/" + (nba ? "nba/500-dark/" + d[2] : "soccer/500/" + d[0]) + ".png";
                p.row(a.cards.logo(t, 80), t.name, Sports.isMine(t), () -> { a.toggleTeam(t); p.redraw(); });
            }
        }).show();
    }

    void newsPage() {
        new Panel("Notícias", p -> {
            for (final String[] s : Data.SECTIONS)
                p.row("news", s[1], a.pref("newsSec", "").equals(s[0]) ? "Escolhido" : null, () -> { a.set("newsSec", s[0]); a.closeOver(); a.loadNews(); });
        }).show();
    }

    void cityPage() {
        final EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setHint("Ex.: Belo Horizonte");
        e.setText(a.pref("city", ""));
        e.setSelectAllOnFocus(true);   // digitar troca a cidade antiga
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, k.px(30));
        e.setTypeface(k.b5);
        e.setTextColor(Kit.TEXT);
        e.setHintTextColor(Kit.MUTED);
        e.setBackground(null);
        e.setPadding(k.px(28), 0, k.px(28), 0);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        new Panel("Cidade do clima", p -> {
            Card c = new Card(k, Card.RING, 14);
            c.key = "campo";
            c.setBackground(k.round(Kit.INK, 14));
            if (e.getParent() != null) ((FrameLayout) e.getParent()).removeView(e);
            c.addView(e, new FrameLayout.LayoutParams(-1, k.px(76)));
            c.act = () -> { e.requestFocus(); ((InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).showSoftInput(e, 0); };
            k.add(p.list, c, 10, -1, 76, 0);
            k.add(p.list, new View(a), 0, -1, 14, 0);
            p.row("check", "Usar esta cidade", null, () -> saveCity(e.getText().toString().trim()));
            p.row("pin", "Detectar pela internet", null, () -> saveCity(""));
        }).show();
    }
    void saveCity(String v) {
        final String old = a.pref("city", "");
        a.set("city", v);
        a.closeOver();
        a.loadWeather(() -> { a.set("city", old); if (!v.isEmpty()) a.say("Não achei " + v + ". Confira o nome e a internet.", 6000); });
        a.say(v.isEmpty() ? "A cidade será detectada pela internet." : "Buscando o clima de " + v + "…");
    }
}
