package com.lisinho.fire;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** O jogo aberto: placar grande, quartos ou gols, números, destaques e o botão de seguir o time. Atualiza a cada 30 s. */
final class Game extends Over {
    final Sports.Match m;
    final Sports.Sides s;
    FrameLayout head, body;
    ImageView stadium;
    boolean got;

    Game(MainActivity a, Sports.Match m) { super(a); this.m = m; s = Sports.sides(m); }

    static final String[][] NBA = {{"fieldGoalPct", "Arremessos", "%"}, {"threePointFieldGoalPct", "Bolas de 3", "%"}, {"totalRebounds", "Rebotes", ""}, {"assists", "Assistências", ""}, {"turnovers", "Erros", ""}};
    static final String[][] FOOT = {{"possessionPct", "Posse de bola", "%"}, {"totalShots", "Finalizações", ""}, {"shotsOnTarget", "No gol", ""}, {"wonCorners", "Escanteios", ""}, {"foulsCommitted", "Faltas", ""}};
    static final String[][] LEAD = {{"points", "Pontos", "0"}, {"pointsPerGame", "Pontos por jogo", "0"}, {"rebounds", "Rebotes", "1"}, {"reboundsPerGame", "Rebotes por jogo", "1"}, {"assists", "Assistências", "2"}, {"assistsPerGame", "Assist. por jogo", "2"}};

    @Override void build() {
        FrameLayout.LayoutParams full = new FrameLayout.LayoutParams(-1, -1);
        stadium = k.image(ImageView.ScaleType.CENTER_CROP);
        el.addView(stadium, full);
        int i = Kit.INK & 0xFFFFFF;
        el.addView(k.fill(k.shade(new Kit.Grad(0, new int[]{Sports.css(s.ca, .92), Sports.css(s.ca, .35), Sports.css(s.cb, .35), Sports.css(s.cb, .92)}, new float[]{0, .32f, .68f, 1}),
                new Kit.Grad(270, new int[]{0xF7000000 | i, 0xCC000000 | i, 0x80000000 | i}, new float[]{0, .56f, 1}))), full);
        head = k.at(el, k.frame(), 96, 48, 1728, 370);
        body = k.at(el, k.frame(), 96, 424, 1728, 520);
        k.atBottom(el, buttons(follow(s.a), follow(s.b), backButton()), 96, 46);
        paintHead();
        wait("Buscando os detalhes do jogo…");
        load.run();
    }

    Card follow(final Sports.Team t) {
        boolean f = Sports.isMine(t);
        final Card c = cards.button(f ? "check" : "star", (f ? "Seguindo o " : "Seguir o ") + t.name, "f:" + t.k, null);
        c.act = () -> {
            boolean now = a.toggleTeam(t);
            cards.relabel(c, now ? "check" : "star", (now ? "Seguindo o " : "Seguir o ") + t.name);
            a.say(now ? "Você segue o " + t.name + ". Os jogos dele aparecem primeiro e o Lisinho avisa quando começarem." : "Você deixou de seguir o " + t.name + ".", 6000);
        };
        return c;
    }

    void wait(String msg) {
        body.removeAllViews();
        TextView t = k.text(msg, 28, Kit.MUTED, k.b5);
        t.setGravity(Gravity.CENTER);
        k.at(body, t, 0, 120, -1, -2);
    }

    void paintHead() {
        head.removeAllViews();
        LinearLayout st = k.vbox();
        st.setGravity(Gravity.CENTER_HORIZONTAL);
        k.add(st, k.pill((m.live() && !m.st.contains("HALF") ? "Ao vivo, " : "") + Sports.status(m), 27, m.live() ? Kit.LIVE : 0x33FFFFFF), 0);
        k.add(st, k.text(m.league + (m.venue.isEmpty() ? "" : ", " + m.venue), 25, Kit.TEXT, k.b5), 10);
        head.addView(st, new FrameLayout.LayoutParams(-1, -2));

        k.at(head, team(s.a, false), 0, 110, 640, 236);
        k.atRight(head, team(s.b, true), 0, 110, 640, 236);
        LinearLayout sc = k.hbox();
        sc.setGravity(Gravity.CENTER);
        if (m.pre()) k.add(sc, k.text("x", 90, 0xB3FFFFFF, k.c7), 0);
        else for (int i = 0; i < 2; i++) {
            Sports.Team t = i == 0 ? s.a : s.b, o = i == 0 ? s.b : s.a;
            TextView v = k.shadow(k.text(String.valueOf(t.score()), 210, Kit.TEXT, k.c7));
            if (t.score() < o.score()) v.setAlpha(.55f);
            k.add(sc, v, i == 0 ? 0 : 46);
        }
        k.at(head, sc, 540, 102, 648, 252);
    }
    LinearLayout team(Sports.Team t, boolean right) {
        LinearLayout l = k.hbox(), n = k.vbox();
        l.setGravity(Gravity.CENTER_VERTICAL | (right ? Gravity.END : Gravity.START));
        n.setGravity(right ? Gravity.END : Gravity.START);
        TextView h = Kit.lines(k.text(t.name, 58, Kit.TEXT, k.c6), 2);
        h.setMaxWidth(k.px(330));
        h.setGravity(right ? Gravity.END : Gravity.START);
        k.add(n, h, 0);
        String r = Sports.record(t, m.nba);
        if (!r.isEmpty()) k.add(n, k.text(r, 26, 0xFFDDE3EC, k.b5), 8);
        ImageView lg = cards.logo(t, 250);
        if (right) { k.add(l, n, 0); k.add(l, lg, 34, 236, 236, 0); } else { k.add(l, lg, 0, 236, 236, 0); k.add(l, n, 34); }
        return l;
    }

    // ---------------------------------------------------------------- detalhes

    final Runnable load = new Runnable() {
        @Override public void run() {
            if (closed) return;
            a.io.execute(() -> {
                JSONObject j = null;
                try { j = new JSONObject(Net.text(Sports.ESPN + (m.nba ? "basketball/nba" : "soccer/" + m.slug) + "/summary?" + Sports.PT + "&event=" + m.id, null)); }
                catch (Exception ignored) { }
                final JSONObject f = j;
                a.ui.post(() -> { if (!closed) done(f); });
            });
        }
    };
    @Override void onClose() { a.ui.removeCallbacks(load); }

    void done(JSONObject j) {
        if (j == null) { if (!got) wait("Não deu para buscar os detalhes agora."); }
        else try {
            got = true;
            JSONObject h = j.optJSONObject("header"), c = h == null || h.optJSONArray("competitions") == null ? null : h.optJSONArray("competitions").optJSONObject(0);
            JSONObject st = c == null ? null : c.optJSONObject("status");
            if (st != null) {
                m.state = Sports.str(st.getJSONObject("type"), "state");
                m.st = Sports.str(st.getJSONObject("type"), "name");
                m.period = st.optInt("period", m.period);
                if (!st.isNull("displayClock")) m.clock = st.optString("displayClock");
                JSONArray cs = c.optJSONArray("competitors");
                for (int i = 0; cs != null && i < cs.length(); i++) {
                    JSONObject x = cs.getJSONObject(i), tm = x.optJSONObject("team");
                    Sports.Team t = "home".equals(x.optString("homeAway")) ? m.home : m.away;
                    if (!x.isNull("score")) t.s = x.optString("score");
                    if (!Sports.str(tm, "form").isEmpty()) t.form = tm.optString("form");
                }
            }
            JSONObject gi = j.optJSONObject("gameInfo"), v = gi == null ? null : gi.optJSONObject("venue");
            if (!Sports.str(v, "fullName").isEmpty()) m.venue = v.optString("fullName");
            JSONArray im = v == null ? null : v.optJSONArray("images");
            if (im != null && im.length() > 0 && stadium.getTag() == null)
                Img.load(stadium, Sports.esp(Sports.str(im.optJSONObject(0), "href"), 1280, 720).replace("&transparent=true", ""), 1280, 720, false);
            paintHead();
            fillBody(j, c);
        } catch (JSONException e) { if (body.getChildCount() == 0) wait("Não deu para mostrar os detalhes agora."); }
        a.ui.removeCallbacks(load);
        if (m.live() || Math.abs(m.time - System.currentTimeMillis()) < 15 * MainActivity.MIN || j == null) a.ui.postDelayed(load, 30_000);
    }

    static JSONObject byTeam(JSONArray l, String id) {
        for (int i = 0; l != null && i < l.length(); i++) {
            JSONObject o = l.optJSONObject(i), t = o == null ? null : o.optJSONObject("team");
            if (t != null && id.equals(t.optString("id"))) return o;
        }
        return null;
    }
    static JSONObject named(JSONArray l, String name) {
        for (int i = 0; l != null && i < l.length(); i++) { JSONObject o = l.optJSONObject(i); if (o != null && name.equals(o.optString("name"))) return o; }
        return null;
    }
    static int num(JSONObject o) { try { return (int) Math.round(Double.parseDouble(o.optString("displayValue").replace("%", ""))); } catch (Exception e) { return 0; } }

    LinearLayout box(LinearLayout col, String title) {
        LinearLayout b = k.vbox();
        k.add(b, k.text(title, 34, Kit.TEXT, k.c6), 0);
        k.add(col, b, col.getChildCount() > 0 ? 20 : 0, -1, -2, 0);
        return b;
    }

    void fillBody(JSONObject j, JSONObject c) throws JSONException {
        body.removeAllViews();
        LinearLayout all = k.vbox(), cols = k.hbox(), left = k.vbox(), right = k.vbox();
        cols.setGravity(Gravity.TOP);
        k.add(cols, left, 0, 820, -2, 0);
        k.add(cols, right, 88, 820, -2, 0);
        cols.setMinimumHeight(k.px(226));

        if (m.nba && !m.pre() && c != null) quarters(box(left, "Placar por quarto"), c.optJSONArray("competitors"));
        if (!m.nba && !m.pre()) goals(box(left, "Gols e expulsões"), j.optJSONArray("keyEvents"));
        JSONArray wp = j.optJSONArray("winprobability");
        boolean chance = m.nba && m.live() && wp != null && wp.length() > 0;
        if (chance) {
            int pb = (int) Math.max(1, Math.min(99, Math.round(wp.getJSONObject(wp.length() - 1).optDouble("homeWinPercentage", .5) * 100))), pa = 100 - pb;   // na NBA o mandante fica à direita
            LinearLayout b = box(right, "Chance de vitória");
            k.add(b, bar(pa, pb, 14), 12, -1, 14, 0);
            FrameLayout p = new FrameLayout(a);
            p.addView(k.text(s.a.name + " " + pa + "%", 26, Kit.TEXT, k.b6), new FrameLayout.LayoutParams(-2, -2));
            p.addView(k.text(s.b.name + " " + pb + "%", 26, Kit.TEXT, k.b6), new FrameLayout.LayoutParams(-2, -2, Gravity.END));
            k.add(b, p, 8, -1, -2, 0);
        }
        JSONObject bs = j.optJSONObject("boxscore");
        JSONObject xa = bs == null ? null : byTeam(bs.optJSONArray("teams"), s.a.id), xb = bs == null ? null : byTeam(bs.optJSONArray("teams"), s.b.id);
        JSONArray sa = xa == null ? null : xa.optJSONArray("statistics"), sb = xb == null ? null : xb.optJSONArray("statistics");
        if (!m.pre() && sa != null && sb != null && sa.length() > 0) {
            LinearLayout b = box(right, m.nba ? "Comparação" : "Números do jogo");
            String[][] w = m.nba ? NBA : FOOT;
            for (int i = 0; i < (chance ? 3 : w.length); i++) {
                JSONObject x = named(sa, w[i][0]), y = named(sb, w[i][0]);
                if (x == null || y == null) continue;
                int va = num(x), vb = num(y);
                LinearLayout r = k.add(b, k.hbox(), 8, -1, -2, 0), mid = k.vbox();
                k.add(r, k.text(va + w[i][2], 34, Kit.TEXT, k.c6), 0, 86, -2, 0);
                k.add(r, mid, 0, 0, -2, 1);
                TextView l = k.text(w[i][1], 23, Kit.SOFT, k.b5), v = k.text(vb + w[i][2], 34, Kit.TEXT, k.c6);
                l.setGravity(Gravity.CENTER);
                k.add(mid, l, 0, -1, -2, 0);
                k.add(mid, bar(va, vb, 10), 4, -1, 10, 0);
                v.setGravity(Gravity.END);
                k.add(r, v, 0, 86, -2, 0);
            }
        }
        if (!m.nba && m.pre() && (!s.a.form.isEmpty() || !s.b.form.isEmpty())) {
            LinearLayout b = box(left, "Últimos jogos");
            for (Sports.Team t : new Sports.Team[]{s.a, s.b}) {
                if (t.form.isEmpty()) continue;
                LinearLayout r = k.add(b, k.hbox(), 10, -1, 56, 0);
                k.add(r, cards.logo(t, 80), 0, 40, 40, 0);
                k.add(r, Kit.lines(k.text(t.name, 28, Kit.TEXT, k.b5), 1), 18, 300, -2, 0);
                for (char x : t.form.toCharArray()) {
                    TextView v = k.text(String.valueOf(x), 24, Kit.TEXT, k.b6);
                    v.setGravity(Gravity.CENTER);
                    v.setBackground(k.round(x == 'V' || x == 'W' ? 0xFF1F8F52 : x == 'D' || x == 'L' ? 0xFFB5322F : 0xFF4A5568, 8));
                    k.add(r, v, 8, 42, 42, 0);
                }
            }
        }
        if (left.getChildCount() + right.getChildCount() > 0) k.add(all, cols, 0, -1, -2, 0);
        if (m.nba) stars(all, j.optJSONArray("leaders"));
        if (all.getChildCount() == 0) { wait("A ESPN ainda não publicou detalhes deste jogo."); return; }
        body.addView(all, new FrameLayout.LayoutParams(-1, -2));
    }

    void quarters(LinearLayout b, JSONArray comp) {
        JSONObject la = byTeam(comp, s.a.id), lb = byTeam(comp, s.b.id);
        JSONArray qa = la == null ? null : la.optJSONArray("linescores"), qb = lb == null ? null : lb.optJSONArray("linescores");
        int n = Math.max(4, qa == null ? 0 : qa.length());
        for (int r = 0; r < 3; r++) {
            LinearLayout l = k.add(b, k.hbox(), r == 0 ? 10 : 0, -1, r == 0 ? 40 : 50, 0);
            JSONArray q = r == 1 ? qa : qb;
            for (int i = -1; i <= n; i++) {
                String v = r == 0 ? (i < 0 ? "" : i == n ? "Total" : i > 3 ? "P" + (i - 3) : (i + 1) + "º")
                        : i < 0 ? (r == 1 ? s.a : s.b).name : i == n ? String.valueOf((r == 1 ? s.a : s.b).score())
                        : q == null || q.optJSONObject(i) == null ? "" : q.optJSONObject(i).optString("displayValue");
                TextView t = k.text(v, r == 0 ? 28 : 38, r == 0 ? Kit.MUTED : Kit.TEXT, i == n && r > 0 ? k.c7 : k.c5);
                t.setSingleLine(true);
                if (i >= 0) t.setGravity(Gravity.CENTER);
                k.add(l, t, 0, i < 0 ? 240 : 88, -2, 0);
            }
        }
    }

    void goals(LinearLayout b, JSONArray ev) {
        List<JSONObject> l = new ArrayList<>();
        for (int i = 0; ev != null && i < ev.length(); i++) {
            JSONObject e = ev.optJSONObject(i), t = e == null ? null : e.optJSONObject("type");
            if (e != null && (e.optBoolean("scoringPlay") || Sports.str(t, "type").matches(".*(red-card|penalty---missed).*"))) l.add(e);
        }
        if (l.isEmpty()) k.add(b, k.text("Nenhum gol até agora.", 26, Kit.MUTED, k.b5), 14);
        for (JSONObject e : l.subList(Math.max(0, l.size() - 6), l.size())) {
            String type = Sports.str(e.optJSONObject("type"), "type");
            JSONArray pp = e.optJSONArray("participants");
            JSONObject p0 = pp == null ? null : pp.optJSONObject(0);
            String who = Sports.str(p0 == null ? null : p0.optJSONObject("athlete"), "displayName");
            if (who.isEmpty()) who = Sports.str(e.optJSONObject("type"), "text");
            boolean red = type.contains("red-card");
            LinearLayout r = k.add(b, k.hbox(), 0, -1, 54, 0);
            k.add(r, k.text(Sports.str(e.optJSONObject("clock"), "displayValue"), 34, Kit.TEXT, k.c6), 0, 104, -2, 0);
            JSONObject tm = e.optJSONObject("team");
            if (tm != null) k.add(r, cards.logo(tm.optString("id").equals(s.a.id) ? s.a : s.b, 80), 0, 40, 40, 0);
            k.add(r, k.fill(k.round(red ? Kit.LIVE : 0xFFFFFFFF, red ? 3 : 9)), 18, red ? 17 : 18, red ? 24 : 18, 0);
            k.add(r, k.text(who + (red ? ", expulso" : type.contains("own") ? ", contra" : type.contains("penalty") ? (e.optBoolean("scoringPlay") ? ", de pênalti" : ", perdeu o pênalti") : ""), 28, Kit.TEXT, k.b5), 16);
        }
    }

    void stars(LinearLayout all, JSONArray leaders) {
        final class P { String l, n, v, h; int o; }
        List<P> out = new ArrayList<>();
        for (Sports.Team t : new Sports.Team[]{s.a, s.b}) {
            JSONObject L = byTeam(leaders, t.id);
            JSONArray c = L == null ? null : L.optJSONArray("leaders");
            for (String[] d : LEAD) {
                JSONObject x = named(c, d[0]);
                JSONArray w = x == null ? null : x.optJSONArray("leaders");
                JSONObject p = w == null ? null : w.optJSONObject(0), at = p == null ? null : p.optJSONObject("athlete");
                if (at == null) continue;
                P q = new P();
                q.l = d[1]; q.o = Integer.parseInt(d[2]); q.v = p.optString("displayValue");
                q.n = Sports.str(at, "shortName").isEmpty() ? Sports.str(at, "displayName") : Sports.str(at, "shortName");
                JSONObject h = at.optJSONObject("headshot");
                q.h = h != null ? Sports.str(h, "href") : Sports.str(at, "headshot");
                out.add(q);
            }
        }
        if (out.isEmpty()) return;
        Collections.sort(out, (x, y) -> x.o - y.o);
        LinearLayout b = box(all, m.pre() ? "Destaques da temporada" : "Destaques do jogo"), row = k.add(b, k.hbox(), 12, -1, 122, 0);
        for (int i = 0; i < Math.min(4, out.size()); i++) {
            P p = out.get(i);
            FrameLayout f = new FrameLayout(a);
            f.setBackground(k.round(0xD60F141E, 16));
            f.setClipToOutline(true);
            ImageView iv = k.at(f, k.image(ImageView.ScaleType.FIT_CENTER), 0, 18, 142, 104);
            if (!p.h.isEmpty()) Img.load(iv, Sports.esp(p.h, 260, 190), 260, 190, true);
            LinearLayout v = k.at(f, k.vbox(), 154, 28, 180, -2);
            k.add(v, Kit.lines(k.text(p.l, 22, Kit.MUTED, k.b5), 1), 0);
            k.add(v, Kit.lines(k.text(p.n, 25, Kit.TEXT, k.b6), 1), 2);
            TextView n = k.text(p.v, 58, Kit.TEXT, k.c7);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL);
            lp.rightMargin = k.px(20);
            f.addView(n, lp);
            k.add(row, f, i > 0 ? 24 : 0, 414, 122, 0);
        }
    }

    View bar(int x, int y, float h) {
        LinearLayout l = k.hbox();
        for (int i = 0; i < 2; i++) {
            GradientDrawable d = k.round(Sports.bright(i == 0 ? s.ca : s.cb), h / 2);
            k.add(l, k.fill(d), i == 0 ? 0 : 4, 0, h, x + y == 0 ? 1 : Math.max(.01f, i == 0 ? x : y));
        }
        return l;
    }
}
