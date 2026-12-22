package com.lisinho.fire;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Futebol e NBA pela ESPN: jogos ao vivo, próximos 7 dias, times seguidos e cores dos times. */
final class Sports {
    private Sports() { }

    static final String ESPN = "https://site.api.espn.com/apis/site/v2/sports/", PT = "lang=pt&region=br";
    static final String[] LEAGUES = {"bra.1", "bra.copa_do_brazil", "conmebol.libertadores", "conmebol.sudamericana",
            "uefa.champions", "eng.1", "esp.1", "ita.1"};
    static final long HOUR = 3600_000L, DAY = 24 * HOUR;
    static final Locale BR = new Locale("pt", "BR");

    static final class Star { String n, v, h; }

    static final class Team {
        String k = "", id = "", name = "", logo = "", c = "", ca = "", s = "", rec = "", form = "";
        Star star;
        int score() { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; } }

        JSONObject json() throws JSONException {
            JSONObject o = new JSONObject().put("k", k).put("id", id).put("name", name).put("logo", logo).put("c", c)
                    .put("ca", ca).put("s", s).put("rec", rec).put("form", form);
            if (star != null) o.put("sn", star.n).put("sv", star.v).put("sh", star.h);
            return o;
        }
        static Team of(JSONObject o) {
            Team t = new Team();
            t.k = o.optString("k"); t.id = o.optString("id"); t.name = o.optString("name"); t.logo = o.optString("logo");
            t.c = o.optString("c"); t.ca = o.optString("ca"); t.s = o.optString("s"); t.rec = o.optString("rec"); t.form = o.optString("form");
            if (o.has("sn")) { t.star = new Star(); t.star.n = o.optString("sn"); t.star.v = o.optString("sv"); t.star.h = o.optString("sh"); }
            return t;
        }
    }

    static final class Match {
        String id = "", slug = "", league = "", state = "", st = "", clock = "", venue = "";
        boolean nba, timed = true, next;
        long time;
        int period;
        Team home, away;
        boolean live() { return "in".equals(state); }
        boolean pre() { return "pre".equals(state); }
        boolean post() { return "post".equals(state); }

        JSONObject json() throws JSONException {
            return new JSONObject().put("id", id).put("slug", slug).put("league", league).put("state", state).put("st", st)
                    .put("clock", clock).put("venue", venue).put("nba", nba).put("timed", timed).put("next", next)
                    .put("time", time).put("period", period).put("home", home.json()).put("away", away.json());
        }
        static Match of(JSONObject o) throws JSONException {
            Match m = new Match();
            m.id = o.optString("id"); m.slug = o.optString("slug"); m.league = o.optString("league"); m.state = o.optString("state");
            m.st = o.optString("st"); m.clock = o.optString("clock"); m.venue = o.optString("venue"); m.nba = o.optBoolean("nba");
            m.timed = o.optBoolean("timed", true); m.next = o.optBoolean("next"); m.time = o.optLong("time"); m.period = o.optInt("period");
            m.home = Team.of(o.getJSONObject("home")); m.away = Team.of(o.getJSONObject("away"));
            return m;
        }
    }

    static String save(List<Match> l) {
        JSONArray a = new JSONArray();
        try { for (Match m : l) a.put(m.json()); } catch (JSONException ignored) { }
        return a.toString();
    }
    static List<Match> read(String s) {
        List<Match> l = new ArrayList<>();
        if (s == null) return l;
        try { JSONArray a = new JSONArray(s); for (int i = 0; i < a.length(); i++) l.add(Match.of(a.getJSONObject(i))); }
        catch (JSONException ignored) { }
        return l;
    }

    // ================================================================ times seguidos

    static volatile List<Team> my = new ArrayList<>();
    static boolean isMine(Team t) { for (Team x : my) if (x.k.equals(t.k)) return true; return false; }
    static boolean mine(Match m) { return isMine(m.home) || isMine(m.away); }

    // ================================================================ leitura da ESPN

    /** "2026-12-26T12:30Z" (com ou sem segundos). */
    static long date(String s) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(s.substring(0, 16)).getTime();
        } catch (Exception e) { return 0; }
    }
    /** optString que não devolve "null" escrito. */
    static String str(JSONObject o, String k) { return o == null || o.isNull(k) ? "" : o.optString(k); }

    static Match event(JSONObject e, String slug, String league) throws JSONException {
        JSONObject c0 = e.getJSONArray("competitions").getJSONObject(0);
        JSONObject st = e.optJSONObject("status");
        if (st == null) st = c0.optJSONObject("status");
        if (st == null) return null;
        JSONObject type = st.getJSONObject("type"), venue = c0.optJSONObject("venue");
        Match m = new Match();
        m.nba = "nba".equals(slug);
        m.id = str(e, "id"); m.slug = slug; m.league = league; m.time = date(str(e, "date"));
        m.timed = e.optBoolean("timeValid", true) && c0.optBoolean("timeValid", true);
        m.state = str(type, "state"); m.st = str(type, "name"); m.clock = str(st, "displayClock"); m.period = st.optInt("period");
        m.venue = str(venue, "fullName");
        JSONArray comp = c0.getJSONArray("competitors");
        for (int i = 0; i < comp.length(); i++) {
            JSONObject t = comp.getJSONObject(i), tm = t.getJSONObject("team");
            Team o = new Team();
            o.id = str(tm, "id"); o.k = (m.nba ? "n" : "f") + o.id;
            o.name = tm.isNull("shortDisplayName") ? str(tm, "displayName") : str(tm, "shortDisplayName");
            String logo = str(tm, "logoDark").isEmpty() ? str(tm, "logo") : str(tm, "logoDark");
            JSONArray logos = tm.optJSONArray("logos");
            if (logo.isEmpty() && logos != null && logos.length() > 0) logo = str(logos.optJSONObject(0), "href");
            o.logo = logo.replace("/scoreboard/", "/");
            o.c = str(tm, "color"); o.ca = str(tm, "alternateColor"); o.form = str(t, "form");
            JSONObject so = t.optJSONObject("score");
            o.s = so != null ? str(so, "displayValue") : str(t, "score");
            JSONArray rec = t.optJSONArray("records"), lead = t.optJSONArray("leaders");
            if (rec != null && rec.length() > 0) o.rec = str(rec.optJSONObject(0), "summary");
            for (int k = 0; lead != null && k < lead.length(); k++) {
                JSONObject l = lead.getJSONObject(k);
                String n = str(l, "name");
                JSONArray who = l.optJSONArray("leaders");
                if (!(n.equals("points") || n.equals("pointsPerGame")) || who == null || who.length() == 0) continue;
                JSONObject a = who.getJSONObject(0).optJSONObject("athlete");
                if (a == null) break;
                o.star = new Star();
                o.star.n = str(a, "shortName").isEmpty() ? str(a, "displayName") : str(a, "shortName");
                o.star.v = str(who.getJSONObject(0), "displayValue"); o.star.h = str(a, "headshot");
                break;
            }
            if ("home".equals(str(t, "homeAway"))) m.home = o; else m.away = o;
        }
        return m.home != null && m.away != null ? m : null;
    }

    static List<Match> board(String json, String slug) throws JSONException {
        List<Match> out = new ArrayList<>();
        JSONObject b = new JSONObject(json);
        JSONArray lg = b.optJSONArray("leagues"), ev = b.optJSONArray("events");
        String league = "nba".equals(slug) ? "NBA" : lg != null && lg.length() > 0 ? str(lg.optJSONObject(0), "name") : "";
        for (int i = 0; ev != null && i < ev.length(); i++) {
            try { Match m = event(ev.getJSONObject(i), slug, league); if (m != null) out.add(m); } catch (JSONException ignored) { }
        }
        return out;
    }

    // ---------------------------------------------------------------- futebol

    static volatile List<Match> footNow = new ArrayList<>(), footDays = new ArrayList<>();
    static final Map<String, Match> nextGames = Collections.synchronizedMap(new HashMap<>());
    static final Map<String, Long> nextAt = Collections.synchronizedMap(new HashMap<>());
    static final Map<String, Set<String>> calendars = Collections.synchronizedMap(new HashMap<>());

    static void fromCache(Net.Store st) {
        footNow = read(st.read("footNow"));
        footDays = read(st.read("footDays"));
        String s = st.read("nextGames");
        if (s != null) try {
            JSONObject o = new JSONObject(s);
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                JSONObject x = o.getJSONObject(k);
                nextAt.put(k, x.optLong("t"));
                if (x.has("m")) nextGames.put(k, Match.of(x.getJSONObject("m")));
            }
        } catch (JSONException ignored) { }
        for (String old : new String[]{"football", "nba", "news", "weather"}) st.delete(old);   // formatos antigos
    }

    static List<String> slugs() {
        List<String> s = new ArrayList<>();
        Collections.addAll(s, LEAGUES);
        // campeonato de um time seu que joga nos próximos dias e não está na lista (ex.: estaduais)
        for (Team t : my) {
            Match m = nextGames.get(t.k);
            if (m != null && m.time < System.currentTimeMillis() + 8 * DAY && !s.contains(m.slug)) s.add(m.slug);
        }
        return s;
    }

    /** Placar de agora: uma chamada por campeonato. */
    static void loadFootball(Net.Store st) throws Exception {
        List<Match> out = new ArrayList<>();
        boolean any = false;
        for (String l : slugs()) {
            try {
                String s = Net.text(ESPN + "soccer/" + l + "/scoreboard?" + PT, null);
                out.addAll(board(s, l));
                any = true;
                JSONArray lg = new JSONObject(s).optJSONArray("leagues");
                JSONObject g = lg == null ? null : lg.optJSONObject(0);
                JSONArray cal = g != null && "day".equals(str(g, "calendarType")) ? g.optJSONArray("calendar") : null;
                if (cal == null) { calendars.remove(l); continue; }
                Set<String> days = new HashSet<>();
                for (int i = 0; i < cal.length(); i++) { String d = cal.optString(i); if (d.length() >= 10) days.add(d.substring(0, 10).replace("-", "")); }
                calendars.put(l, days);
            } catch (Exception ignored) { /* uma liga fora do ar não derruba as outras */ }
        }
        if (!any) throw new Exception("ESPN indisponível");
        footNow = out;
        st.write("footNow", save(out));
    }

    /** Dia no horário de Nova York, que é como a ESPN separa as rodadas. */
    static String usDay(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        return f.format(new Date(ms));
    }

    /** Próximos 7 dias. A ESPN só aceita um dia por vez; nos campeonatos com calendário, pede só os dias com jogo. */
    static void loadFootDays(Net.Store st) throws Exception {
        final List<Match> out = Collections.synchronizedList(new ArrayList<>());
        final int[] ok = {0};
        ExecutorService pool = Executors.newFixedThreadPool(3);
        for (final String l : slugs()) for (int i = 0; i < 8; i++) {
            final String d = usDay(System.currentTimeMillis() + i * DAY);
            Set<String> cal = calendars.get(l);
            if (cal != null && !cal.contains(d)) continue;
            pool.execute(() -> {
                try {
                    List<Match> b = board(Net.text(ESPN + "soccer/" + l + "/scoreboard?" + PT + "&dates=" + d, null), l);
                    synchronized (ok) { ok[0]++; out.addAll(b); }
                } catch (Exception ignored) { }
            });
        }
        pool.shutdown();
        pool.awaitTermination(4, TimeUnit.MINUTES);
        if (ok[0] == 0) throw new Exception("ESPN indisponível");
        footDays = new ArrayList<>(out);
        st.write("footDays", save(footDays));
    }

    /** Próximo jogo de cada time seguido, mesmo que falte mais de uma semana. true = mudou algo. */
    static boolean loadNext(Net.Store st) {
        boolean any = false;
        long now = System.currentTimeMillis();
        for (Team t : my) {
            if (!t.k.startsWith("f")) continue;
            Match had = nextGames.get(t.k);
            Long at = nextAt.get(t.k);
            if (at != null && now - at < 12 * HOUR && (had == null || had.time > now - 3 * HOUR)) continue;
            try {
                JSONArray ev = new JSONObject(Net.text(ESPN + "soccer/all/teams/" + t.id + "/schedule?fixture=true&" + PT, null)).optJSONArray("events");
                JSONObject best = null;
                for (int i = 0; ev != null && i < ev.length(); i++) {
                    JSONObject e = ev.getJSONObject(i);
                    long d = date(str(e, "date"));
                    if (d > now - 2 * HOUR && (best == null || d < date(str(best, "date")))) best = e;
                }
                Match m = null;
                if (best != null) {
                    JSONObject lg = best.getJSONObject("league");
                    m = event(best, str(lg, "slug"), str(lg, "name"));
                }
                if (m != null) {
                    m.next = true;
                    for (Team x : new Team[]{m.home, m.away}) { x.s = ""; if (x.k.equals(t.k)) { x.c = t.c; x.ca = t.ca; } }
                    nextGames.put(t.k, m);
                } else nextGames.remove(t.k);
                nextAt.put(t.k, now);
                any = true;
            } catch (Exception ignored) { }
        }
        if (any) try {
            JSONObject o = new JSONObject();
            for (Map.Entry<String, Long> e : new HashMap<>(nextAt).entrySet()) {
                JSONObject x = new JSONObject().put("t", e.getValue());
                Match m = nextGames.get(e.getKey());
                if (m != null) x.put("m", m.json());
                o.put(e.getKey(), x);
            }
            st.write("nextGames", o.toString());
        } catch (JSONException ignored) { }
        return any;
    }

    static List<Match> football() {
        List<Match> next = new ArrayList<>();
        for (Team t : my) { Match m = nextGames.get(t.k); if (m != null) next.add(m); }
        List<Match> l = merge(6, 168, footNow, footDays, next);
        return l.size() > 30 ? new ArrayList<>(l.subList(0, 30)) : l;
    }

    // ---------------------------------------------------------------- NBA

    static List<Match> loadNba(Net.Store st) throws Exception {
        String base = ESPN + "basketball/nba/scoreboard?" + PT;
        List<Match> a = board(Net.text(base, null), "nba"), b = new ArrayList<>();
        try { b = board(Net.text(base + "&dates=" + usDay(System.currentTimeMillis() + DAY), null), "nba"); } catch (Exception ignored) { }
        List<Match> l = merge(14, 48, a, b);
        st.write("nba2", save(l));
        return l;
    }

    // ---------------------------------------------------------------- ordem

    /** Junta listas sem repetir jogo (a primeira manda) e corta o que está fora da janela de horas. */
    @SafeVarargs static List<Match> merge(int back, int ahead, List<Match>... lists) {
        Set<String> seen = new HashSet<>();
        List<Match> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (List<Match> l : lists) for (Match m : l) {
            if (!seen.add(m.id)) continue;
            if (!m.live() && (m.time < now - back * HOUR || (m.time > now + ahead * HOUR && !m.next))) continue;
            out.add(m);
        }
        sort(out);
        return out;
    }
    private static int rank(Match m) { return m.live() ? 0 : m.pre() ? 1 : 2; }
    /** Jogo do seu time (até 2 dias), ao vivo, próximo jogo distante do seu time, depois os outros. */
    private static int place(Match m) {
        if (mine(m)) return m.time < System.currentTimeMillis() + 2 * DAY ? rank(m) : 4;
        return m.live() ? 3 : m.pre() ? 5 : 6;
    }
    static void sort(List<Match> l) {
        final Map<Match, Integer> pl = new HashMap<>();
        for (Match m : l) pl.put(m, place(m));
        Collections.sort(l, (x, y) -> {
            int a = pl.get(x), b = pl.get(y);
            if (a != b) return a - b;
            return rank(x) == 2 ? Long.compare(y.time, x.time) : Long.compare(x.time, y.time);
        });
    }
    static boolean liveOrSoon(List<Match> l) {
        long now = System.currentTimeMillis();
        for (Match m : l) if (m.live() || (m.pre() && m.time - now < 20 * 60_000L && m.time > now - 3 * HOUR)) return true;
        return false;
    }
    static int liveCount(List<Match> l) { int n = 0; for (Match m : l) if (m.live()) n++; return n; }

    // ================================================================ textos

    static String when(Match m) {
        Calendar d = Calendar.getInstance(), n = Calendar.getInstance();
        d.setTimeInMillis(m.time);
        Date dt = new Date(m.time);
        String t = new SimpleDateFormat("HH:mm", BR).format(dt), dow = Data.cap(new SimpleDateFormat("EEE", BR).format(dt).replace(".", ""));
        String date = dow + " " + new SimpleDateFormat("dd/MM", BR).format(dt);
        int hour = d.get(Calendar.HOUR_OF_DAY);
        for (Calendar c : new Calendar[]{d, n}) { c.set(Calendar.HOUR_OF_DAY, 12); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); }
        long days = Math.round((d.getTimeInMillis() - n.getTimeInMillis()) / (double) DAY);
        if (!m.timed) return date + ", a definir";
        if (days == 0) return "Hoje " + t;
        if (days == 1) return t.equals("00:00") ? "Hoje à meia-noite" : hour < 5 ? "Madrugada " + t : "Amanhã " + t;
        return (days > 0 && days < 7 ? dow : date) + " " + t;
    }

    /** "3º quarto 4:32", "Intervalo", "67'", "Encerrado", "Sáb 09:30"... */
    static String status(Match m) {
        if (m.pre()) return when(m);
        if (m.post()) return m.st.contains("POSTPONED") || m.st.contains("CANCEL") ? "Adiado" : "Encerrado";
        if (m.st.contains("HALFTIME")) return "Intervalo";
        if (!m.nba) return m.st.contains("SHOOTOUT") ? "Pênaltis" : m.clock;
        String q = m.period > 4 ? "Prorrogação" : m.period + "º quarto";
        return m.st.contains("END_PERIOD") ? "Fim do " + q : q + " " + m.clock;
    }

    static String record(Team t, boolean nba) {
        String[] p = t.rec.split("-");
        if (t.rec.isEmpty()) return "";
        if (nba && p.length > 1) return p[0] + " vitórias, " + p[1] + " derrotas";
        return p.length == 3 ? p[0] + " V, " + p[1] + " E, " + p[2] + " D" : t.rec;
    }

    /** Imagem da ESPN já no tamanho certo (as originais têm 500 px ou mais). */
    static String esp(String url, int w, int h) {
        String p = "https://a.espncdn.com/i/";
        if (url == null || !url.startsWith(p) || url.contains("?")) return url;
        return "https://a.espncdn.com/combiner/i?img=/i/" + url.substring(p.length()) + "&w=" + w + "&h=" + h + "&transparent=true";
    }

    // ================================================================ cores dos times

    static int[] rgb(String h) {
        try { int v = Integer.parseInt(h.replace("#", ""), 16); if (h.replace("#", "").length() == 6) return new int[]{v >> 16 & 255, v >> 8 & 255, v & 255}; }
        catch (Exception ignored) { }
        return new int[]{0x26, 0x32, 0x4a};
    }
    static double light(int[] c) { return (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255; }
    static int[] dim(int[] c, double k) { return new int[]{(int) Math.round(c[0] * k), (int) Math.round(c[1] * k), (int) Math.round(c[2] * k)}; }
    static int css(int[] c, double a) { return (int) Math.round(a * 255) << 24 | c[0] << 16 | c[1] << 8 | c[2]; }
    /** Cor do time em que letra branca continua legível. */
    static int[] solid(String c, String ca) {
        int[] a = rgb(c), b = rgb(ca);
        if (light(a) > 0.5 && light(b) <= 0.5 && light(b) > 0.04) a = b;
        int top = Math.max(a[0], Math.max(a[1], a[2]));
        if (top > 205 && light(a) <= 0.5) a = dim(a, 205.0 / top);   // vermelho e azul puros cansam a vista na TV
        if (top > 170 && Math.min(a[0], Math.min(a[1], a[2])) < 30) a = new int[]{(int) Math.round(a[0] * .8 + 14), (int) Math.round(a[1] * .8 + 18), (int) Math.round(a[2] * .8 + 24)};
        return light(a) > 0.5 ? dim(a, 0.5 / light(a)) : light(a) < 0.07 ? new int[]{a[0] + 26, a[1] + 26, a[2] + 26} : a;
    }
    private static int gap(int[] a, int[] b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); }
    /** Clareia uma cor escura de time para virar barra em fundo escuro. */
    static int bright(int[] c) {
        double l = light(c);
        if (l < 0.4) { int[] o = new int[3]; for (int i = 0; i < 3; i++) o[i] = (int) Math.round(c[i] + (255 - c[i]) * (0.4 - l)); c = o; }
        return css(c, 1);
    }

    /** Lado esquerdo e direito do placar: NBA mostra o visitante primeiro; futebol, o mandante. */
    static final class Sides { Team a, b; int[] ca, cb; }
    static Sides sides(Match m) {
        int[] x = solid(m.home.c, m.home.ca), y = solid(m.away.c, m.away.ca);
        if (gap(x, y) < 90) { int[] z = solid(m.away.ca, m.away.c); y = gap(x, z) >= 90 ? z : dim(y, 0.45); }
        Sides s = new Sides();
        s.a = m.nba ? m.away : m.home; s.b = m.nba ? m.home : m.away;
        s.ca = m.nba ? y : x; s.cb = m.nba ? x : y;
        return s;
    }
    static String score(Match m) {
        Sides s = sides(m);
        return m.pre() ? s.a.name + " x " + s.b.name : s.a.name + " " + s.a.score() + " x " + s.b.score() + " " + s.b.name;
    }
}
