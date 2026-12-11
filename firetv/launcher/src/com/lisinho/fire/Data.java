package com.lisinho.fire;

import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Fontes de dados: clima (Open-Meteo), filmes (TMDB), futebol (ESPN), notícias (g1). */
final class Data {
    private Data() { }

    // ================================================================ CLIMA

    static final class Day {
        String dow;
        int code, max, min, rain;
    }

    static final class Weather {
        String city;
        int temp, feels, code, humidity;
        boolean isDay;
        final List<Day> days = new ArrayList<>();
    }

    /** Resolve a localização: cidade digitada nos Ajustes ou detectada pela conexão. Retorna JSON {name,lat,lon,key}. */
    static JSONObject location(Net.Store st, String cityOverride) throws Exception {
        String key = cityOverride == null ? "" : cityOverride.trim();
        String cached = st.read("loc");
        if (cached != null && st.age("loc") < 24 * 3600_000L) {
            JSONObject j = new JSONObject(cached);
            if (key.equals(j.optString("key"))) return j;
        }
        JSONObject loc = new JSONObject().put("key", key);
        if (!key.isEmpty()) {
            JSONObject g = new JSONObject(Net.text("https://geocoding-api.open-meteo.com/v1/search?count=1&language=pt&name="
                    + URLEncoder.encode(key.replaceAll(",.*", ""), "UTF-8"), null));
            JSONObject r = g.getJSONArray("results").getJSONObject(0);
            loc.put("name", r.getString("name")).put("lat", r.getDouble("latitude")).put("lon", r.getDouble("longitude"));
        } else {
            try {
                JSONObject g = new JSONObject(Net.text("http://ip-api.com/json/?fields=status,city,lat,lon", null));
                loc.put("name", g.getString("city")).put("lat", g.getDouble("lat")).put("lon", g.getDouble("lon"));
            } catch (Exception first) {
                JSONObject g = new JSONObject(Net.text("https://ipapi.co/json/", null));
                loc.put("name", g.getString("city")).put("lat", g.getDouble("latitude")).put("lon", g.getDouble("longitude"));
            }
        }
        st.write("loc", loc.toString());
        return loc;
    }

    static String fetchWeather(Net.Store st, String cityOverride) throws Exception {
        JSONObject loc = location(st, cityOverride);
        String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum"
                        + "&hourly=weather_code&timezone=auto&forecast_days=4",
                loc.getDouble("lat"), loc.getDouble("lon"));
        JSONObject j = new JSONObject(Net.text(url, null));
        j.put("_city", loc.getString("name"));
        String s = j.toString();
        st.write("weather", s);
        return s;
    }

    static Weather parseWeather(String json) throws Exception {
        JSONObject j = new JSONObject(json);
        Weather w = new Weather();
        w.city = j.optString("_city");
        JSONObject c = j.getJSONObject("current");
        w.temp = (int) Math.round(c.getDouble("temperature_2m"));
        w.feels = (int) Math.round(c.getDouble("apparent_temperature"));
        w.code = c.getInt("weather_code");
        w.isDay = c.optInt("is_day", 1) == 1;
        w.humidity = c.optInt("relative_humidity_2m");
        JSONObject d = j.getJSONObject("daily");
        JSONArray t = d.getJSONArray("time");
        SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat out = new SimpleDateFormat("EEE", new Locale("pt", "BR"));
        for (int i = 0; i < t.length(); i++) {
            Day day = new Day();
            String name = out.format(in.parse(t.getString(i))).replace(".", "");
            day.dow = i == 0 ? "Hoje" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
            day.code = dayIconCode(j, i);
            day.max = (int) Math.round(d.getJSONArray("temperature_2m_max").getDouble(i));
            day.min = (int) Math.round(d.getJSONArray("temperature_2m_min").getDouble(i));
            day.rain = d.getJSONArray("precipitation_probability_max").optInt(i, 0);
            w.days.add(day);
        }
        return w;
    }

    /**
     * Ícone do dia. O Open-Meteo marca o dia com o PIOR tempo de qualquer hora (uma garoa às 23h vira "chuva").
     * Só mostra chuva/trovoada se a chuva prevista for de verdade (>= 1 mm e >= 40%); senão, usa o céu mais
     * comum entre 7h e 20h. A chance de chuva continua aparecendo embaixo.
     */
    static int dayIconCode(JSONObject j, int i) throws Exception {
        JSONObject d = j.getJSONObject("daily");
        int code = d.getJSONArray("weather_code").getInt(i);
        JSONArray sums = d.optJSONArray("precipitation_sum");
        double sum = sums == null ? 99 : sums.optDouble(i, 0);
        int prob = d.getJSONArray("precipitation_probability_max").optInt(i, 0);
        JSONObject h = j.optJSONObject("hourly");
        if (code < 51 || (sum >= 1 && prob >= 40) || h == null) return code;
        String day = d.getJSONArray("time").getString(i);
        JSONArray times = h.getJSONArray("time"), codes = h.getJSONArray("weather_code");
        java.util.Map<Integer, Integer> count = new java.util.HashMap<>();
        int best = 3, bestN = 0;
        for (int k = 0; k < times.length(); k++) {
            String t = times.getString(k);
            if (!t.startsWith(day)) continue;
            int hr = Integer.parseInt(t.substring(11, 13));
            if (hr < 7 || hr > 20) continue;
            int c = codes.getInt(k);
            if (c >= 51) continue;
            int n = count.containsKey(c) ? count.get(c) + 1 : 1;
            count.put(c, n);
            if (n > bestN || (n == bestN && c > best)) { best = c; bestN = n; }
        }
        return best;
    }

    /** Nome do desenho do clima (res/drawable/w_*.xml), o mesmo da LG e da Samsung. */
    static String iconName(int code, boolean day) {
        if (code == 0) return day ? "w_sun" : "w_moon";
        if (code == 1) return day ? "w_sun_cloud" : "w_moon";
        if (code == 2) return "w_sun_cloud";
        if (code == 3) return "w_cloud";
        if (code == 45 || code == 48) return "w_fog";
        if (code >= 51 && code <= 57) return "w_drizzle";
        if (code >= 61 && code <= 67) return "w_rain";
        if (code >= 71 && code <= 77) return "w_snow";
        if (code >= 80 && code <= 82) return "w_rain";
        if (code >= 95) return "w_storm";
        return "w_temp";
    }

    static String icon(int code, boolean day) {
        if (code == 0) return day ? "☀️" : "🌙";
        if (code == 1) return day ? "🌤️" : "🌙";
        if (code == 2) return "⛅";
        if (code == 3) return "☁️";
        if (code == 45 || code == 48) return "🌫️";
        if (code >= 51 && code <= 57) return "🌦️";
        if (code >= 61 && code <= 67) return "🌧️";
        if (code >= 71 && code <= 77) return "❄️";
        if (code >= 80 && code <= 82) return "🌧️";
        if (code >= 95) return "⛈️";
        return "🌡️";
    }

    static String describe(int code) {
        if (code == 0) return "Céu limpo";
        if (code == 1) return "Poucas nuvens";
        if (code == 2) return "Parcialmente nublado";
        if (code == 3) return "Nublado";
        if (code == 45 || code == 48) return "Neblina";
        if (code >= 51 && code <= 57) return "Garoa";
        if (code >= 61 && code <= 67) return "Chuva";
        if (code >= 71 && code <= 77) return "Neve";
        if (code >= 80 && code <= 82) return "Pancadas de chuva";
        if (code >= 95) return "Tempestade";
        return "";
    }

    // ================================================================ TMDB

    static final class Title {
        int id;
        String type, title, overview, poster, backdrop, year;
        double rating;
        final List<Integer> genres = new ArrayList<>();
    }

    static final class Provider {
        String name, logo;
    }

    /** Gêneros do TMDB (filmes e séries) em português. */
    static String genreName(int id) {
        switch (id) {
            case 28: return "Ação";
            case 12: return "Aventura";
            case 16: return "Animação";
            case 35: return "Comédia";
            case 80: return "Crime";
            case 99: return "Documentário";
            case 18: return "Drama";
            case 10751: return "Família";
            case 14: return "Fantasia";
            case 36: return "História";
            case 27: return "Terror";
            case 10402: return "Música";
            case 9648: return "Mistério";
            case 10749: return "Romance";
            case 878: return "Ficção científica";
            case 53: return "Suspense";
            case 10752: return "Guerra";
            case 37: return "Faroeste";
            case 10759: return "Ação e aventura";
            case 10765: return "Ficção e fantasia";
            case 10768: return "Guerra e política";
            case 10764: return "Reality";
            case 10762: return "Infantil";
            case 10766: return "Novela";
            default: return null;
        }
    }

    static final String IMG = "https://image.tmdb.org/t/p/";

    /** Ponte do Lisinho no Vercel: busca no TMDB com a chave do projeto (para quem não pôs chave própria). */
    static final String TMDB_PROXY = "https://lisinho.vercel.app/api/tmdb?path=";

    private static String tmdb(String key, String path) throws Exception {
        if (key == null || key.isEmpty()) return Net.text(TMDB_PROXY + URLEncoder.encode(path, "UTF-8"), null);
        boolean bearer = key.startsWith("eyJ");
        String url = "https://api.themoviedb.org/3/" + path + (path.contains("?") ? "&" : "?")
                + "language=pt-BR" + (bearer ? "" : "&api_key=" + key);
        return Net.text(url, bearer ? key : null);
    }

    static String fetchTrending(Net.Store st, String key) throws Exception {
        String s = tmdb(key, "trending/all/week");
        st.write("trending", s);
        return s;
    }

    static String fetchCinema(Net.Store st, String key) throws Exception {
        String s = tmdb(key, "movie/now_playing?region=BR");
        st.write("cinema", s);
        return s;
    }

    static List<Title> parseTitles(String json, String defaultType) throws Exception {
        List<Title> list = new ArrayList<>();
        JSONArray r = new JSONObject(json).getJSONArray("results");
        for (int i = 0; i < r.length(); i++) {
            JSONObject o = r.getJSONObject(i);
            String type = o.optString("media_type", defaultType);
            if (!type.equals("movie") && !type.equals("tv")) continue;
            if (o.isNull("poster_path")) continue;
            Title t = new Title();
            t.id = o.getInt("id");
            t.type = type;
            t.title = o.optString("title", o.optString("name"));
            t.overview = o.optString("overview");
            t.poster = o.optString("poster_path");
            t.backdrop = o.isNull("backdrop_path") ? null : o.optString("backdrop_path");
            String date = o.optString("release_date", o.optString("first_air_date", ""));
            t.year = date.length() >= 4 ? date.substring(0, 4) : "";
            t.rating = o.optDouble("vote_average", 0);
            JSONArray g = o.optJSONArray("genre_ids");
            if (g != null) for (int k = 0; k < g.length(); k++) t.genres.add(g.optInt(k));
            list.add(t);
        }
        return list;
    }

    /** Streamings por assinatura no Brasil onde o título está disponível. */
    static List<Provider> providers(String key, Title t) {
        List<Provider> out = new ArrayList<>();
        try {
            JSONObject br = new JSONObject(tmdb(key, t.type + "/" + t.id + "/watch/providers"))
                    .getJSONObject("results").optJSONObject("BR");
            if (br == null) return out;
            JSONArray fr = br.optJSONArray("flatrate");
            if (fr != null) for (int i = 0; i < fr.length(); i++) {
                JSONObject o = fr.getJSONObject(i);
                Provider p = new Provider();
                p.name = o.getString("provider_name");
                p.logo = o.isNull("logo_path") ? null : IMG + "w92" + o.getString("logo_path");
                out.add(p);
            }
        } catch (Exception ignored) { }
        return out;
    }

    // ================================================================ NBA (ESPN)

    static String fetchNba(Net.Store st) throws Exception {
        JSONArray all = new JSONArray();
        String base = "https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard";
        all.put(new JSONObject(Net.text(base, null)));   // rodada de hoje (horário dos EUA)
        SimpleDateFormat us = new SimpleDateFormat("yyyyMMdd", Locale.US);
        us.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        String tomorrow = us.format(new java.util.Date(System.currentTimeMillis() + 24 * 3600_000L));
        try { all.put(new JSONObject(Net.text(base + "?dates=" + tomorrow, null))); } catch (Exception ignored) { }
        String s = all.toString();
        st.write("nba", s);
        return s;
    }

    static List<Match> parseNba(String json) throws Exception {
        List<Match> list = new ArrayList<>();
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        long now = System.currentTimeMillis();
        java.util.Set<String> seen = new java.util.HashSet<>();
        JSONArray all = new JSONArray(json);
        for (int a = 0; a < all.length(); a++) {
            JSONArray ev = all.getJSONObject(a).optJSONArray("events");
            if (ev == null) continue;
            for (int i = 0; i < ev.length(); i++) {
                JSONObject e = ev.getJSONObject(i);
                if (!seen.add(e.optString("id"))) continue;
                Match m = new Match();
                m.league = "NBA";
                try { m.time = iso.parse(e.getString("date")).getTime(); } catch (Exception x) { continue; }
                JSONObject status = e.getJSONObject("status");
                JSONObject type = status.getJSONObject("type");
                m.state = type.optString("state");
                m.clock = status.optString("displayClock");
                m.period = status.optInt("period");
                m.detail = type.optString("shortDetail");
                boolean live = "in".equals(m.state);
                if (!live && (m.time < now - 14 * 3600_000L || m.time > now + 2 * 24 * 3600_000L)) continue;
                JSONArray comp = e.getJSONArray("competitions").getJSONObject(0).getJSONArray("competitors");
                for (int c = 0; c < comp.length(); c++) {
                    JSONObject t = comp.getJSONObject(c);
                    JSONObject team = t.getJSONObject("team");
                    JSONArray rec = t.optJSONArray("records");
                    String record = rec != null && rec.length() > 0 ? rec.getJSONObject(0).optString("summary") : "";
                    String name = team.optString("shortDisplayName", team.optString("displayName"));
                    if ("home".equals(t.optString("homeAway"))) {
                        m.home = name; m.homeLogo = team.optString("logo"); m.homeScore = t.optString("score"); m.homeRecord = record;
                    } else {
                        m.away = name; m.awayLogo = team.optString("logo"); m.awayScore = t.optString("score"); m.awayRecord = record;
                    }
                }
                list.add(m);
            }
        }
        Collections.sort(list, (x, y) -> {
            int rx = rank(x), ry = rank(y);
            if (rx != ry) return rx - ry;
            return rx == 2 ? Long.compare(y.time, x.time) : Long.compare(x.time, y.time);
        });
        return list;
    }

    /** "3º Q 5:12", "Intervalo", "Prorrogação"... */
    static String nbaClock(Match m) {
        String d = m.detail == null ? "" : m.detail.toLowerCase(Locale.ROOT);
        if (d.contains("half")) return "INTERVALO";
        if (d.startsWith("end of")) return "FIM DO " + (m.period > 4 ? "TEMPO EXTRA" : m.period + "º Q");
        String q = m.period > 4 ? "PRORROG." : m.period + "º Q";
        return q + " " + m.clock;
    }

    // ================================================================ FUTEBOL (ESPN)

    static final String[] LEAGUES = {
            "bra.1", "bra.copa_do_brazil", "conmebol.libertadores", "conmebol.sudamericana",
            "uefa.champions", "eng.1", "esp.1", "ita.1"
    };

    static final class Match {
        String league, home, away, homeLogo, awayLogo, homeScore, awayScore, state, clock;
        String homeRecord = "", awayRecord = "", detail;
        int period;
        long time;
    }

    static String fetchFootball(Net.Store st) throws Exception {
        JSONArray all = new JSONArray();
        for (String l : LEAGUES) {
            try {
                all.put(new JSONObject(Net.text("https://site.api.espn.com/apis/site/v2/sports/soccer/" + l
                        + "/scoreboard?lang=pt&region=br", null)));
            } catch (Exception ignored) { /* uma liga fora do ar não derruba as outras */ }
        }
        if (all.length() == 0) throw new Exception("ESPN indisponível");
        String s = all.toString();
        st.write("football", s);
        return s;
    }

    static List<Match> parseFootball(String json) throws Exception {
        List<Match> list = new ArrayList<>();
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        long now = System.currentTimeMillis();
        JSONArray all = new JSONArray(json);
        for (int a = 0; a < all.length(); a++) {
            JSONObject board = all.getJSONObject(a);
            JSONArray lg = board.optJSONArray("leagues");
            String league = lg != null && lg.length() > 0 ? lg.getJSONObject(0).optString("name") : "";
            JSONArray ev = board.optJSONArray("events");
            if (ev == null) continue;
            for (int i = 0; i < ev.length(); i++) {
                JSONObject e = ev.getJSONObject(i);
                Match m = new Match();
                m.league = league;
                try { m.time = iso.parse(e.getString("date")).getTime(); } catch (Exception x) { continue; }
                JSONObject status = e.getJSONObject("status");
                m.state = status.getJSONObject("type").optString("state");
                m.clock = status.optString("displayClock");
                // janela: jogos ao vivo, de hoje que já acabaram (até 6h) e próximos 7 dias
                boolean live = "in".equals(m.state);
                if (!live && (m.time < now - 6 * 3600_000L || m.time > now + 7 * 24 * 3600_000L)) continue;
                JSONArray comp = e.getJSONArray("competitions").getJSONObject(0).getJSONArray("competitors");
                for (int c = 0; c < comp.length(); c++) {
                    JSONObject t = comp.getJSONObject(c);
                    JSONObject team = t.getJSONObject("team");
                    boolean home = "home".equals(t.optString("homeAway"));
                    String name = team.optString("shortDisplayName", team.optString("displayName"));
                    if (home) { m.home = name; m.homeLogo = team.optString("logo"); m.homeScore = t.optString("score"); }
                    else { m.away = name; m.awayLogo = team.optString("logo"); m.awayScore = t.optString("score"); }
                }
                list.add(m);
            }
        }
        Collections.sort(list, (x, y) -> {
            int rx = rank(x), ry = rank(y);
            if (rx != ry) return rx - ry;
            return rx == 2 ? Long.compare(y.time, x.time) : Long.compare(x.time, y.time);
        });
        return list.size() > 20 ? new ArrayList<>(list.subList(0, 20)) : list;
    }

    private static int rank(Match m) {
        return "in".equals(m.state) ? 0 : "pre".equals(m.state) ? 1 : 2;
    }

    static boolean anyLiveOrSoon(List<Match> list) {
        long now = System.currentTimeMillis();
        for (Match m : list) {
            if ("in".equals(m.state)) return true;
            if ("pre".equals(m.state) && m.time - now < 20 * 60_000L) return true;
        }
        return false;
    }

    // ================================================================ NOTÍCIAS (g1)

    static String fetchNews(Net.Store st) throws Exception {
        String s = Net.text("https://g1.globo.com/rss/g1/", null);
        st.write("news", s);
        return s;
    }

    static List<String> parseNews(String xml) throws Exception {
        List<String> out = new ArrayList<>();
        XmlPullParser p = Xml.newPullParser();
        p.setInput(new StringReader(xml));
        boolean inItem = false;
        for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT && out.size() < 20; ev = p.next()) {
            if (ev == XmlPullParser.START_TAG) {
                if ("item".equals(p.getName())) inItem = true;
                else if (inItem && "title".equals(p.getName())) {
                    String t = p.nextText().trim();
                    if (!t.isEmpty() && !t.startsWith("VÍDEOS")) out.add(t);
                }
            } else if (ev == XmlPullParser.END_TAG && "item".equals(p.getName())) {
                inItem = false;
            }
        }
        return out;
    }
}
