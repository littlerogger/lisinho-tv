package com.lisinho.fire;

import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fontes de dados: clima (Open-Meteo), filmes (TMDB) e notícias (g1). Os jogos ficam em Sports. */
final class Data {
    private Data() { }

    // ================================================================ CLIMA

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
                        + "&current=temperature_2m,apparent_temperature,weather_code,is_day,relative_humidity_2m,wind_speed_10m"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,sunrise,sunset,uv_index_max"
                        + "&hourly=weather_code,temperature_2m,precipitation_probability,is_day&timezone=auto&forecast_days=7",
                loc.getDouble("lat"), loc.getDouble("lon"));
        JSONObject j = new JSONObject(Net.text(url, null));
        j.getJSONObject("current").getDouble("temperature_2m");   // resposta estranha: fica com a que já tinha
        j.put("_city", loc.getString("name"));
        String s = j.toString();
        st.write("weather2", s);
        return s;
    }

    static final class Hour { int h, t, code, rain; boolean day; }

    /** Próximas n horas a partir de agora. */
    static List<Hour> nextHours(JSONObject j, int n) {
        List<Hour> out = new ArrayList<>();
        JSONObject h = j.optJSONObject("hourly");
        if (h == null || h.optJSONArray("temperature_2m") == null) return out;
        String from = j.optJSONObject("current").optString("time");
        if (from.length() < 13) return out;
        from = from.substring(0, 13);
        JSONArray t = h.optJSONArray("time");
        for (int i = 0; i < t.length() && out.size() < n; i++) {
            if (t.optString(i).substring(0, 13).compareTo(from) < 0) continue;
            Hour x = new Hour();
            x.h = Integer.parseInt(t.optString(i).substring(11, 13));
            x.t = (int) Math.round(h.optJSONArray("temperature_2m").optDouble(i, 0));
            x.code = h.optJSONArray("weather_code").optInt(i);
            JSONArray d = h.optJSONArray("is_day"), r = h.optJSONArray("precipitation_probability");
            x.day = d == null || d.optInt(i, 1) == 1;
            x.rain = r == null ? 0 : r.optInt(i, 0);
            out.add(x);
        }
        return out;
    }

    /** Vai chover nas próximas horas? (só avisa se agora não estiver chovendo) */
    static Hour rainSoon(JSONObject j) {
        if (j == null || j.optJSONObject("current").optInt("weather_code") >= 51) return null;
        List<Hour> l = nextHours(j, 9);
        for (int i = 1; i < l.size(); i++) if (l.get(i).code >= 51 && l.get(i).rain >= 60) return l.get(i);
        return null;
    }

    static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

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
        String type, title, original = "", overview, poster, backdrop, year;
        double rating;
        final List<Integer> genres = new ArrayList<>();
        String key() { return type + id; }

        /** Mesmo formato do TMDB, para guardar a "Minha lista" e reler com parseTitles. */
        JSONObject json() throws org.json.JSONException {
            return new JSONObject().put("id", id).put("media_type", type).put("title", title).put("original_title", original).put("overview", overview)
                    .put("poster_path", poster).put("backdrop_path", backdrop == null ? JSONObject.NULL : backdrop)
                    .put("release_date", year).put("vote_average", rating).put("genre_ids", new JSONArray(genres));
        }
    }

    static final class Provider {
        String name, via = "", logo;
        String label() { return via.isEmpty() ? name : name + " (no " + via + ")"; }
    }

    static final class Person { String name, role, photo; }

    /** Ficha completa: duração, elenco, logo oficial, trailer, parecidos e onde assistir. */
    static final class Ficha {
        int runtime, seasons;
        String age = "", logo, trailer;
        double ratio = 2.5;
        boolean failed;
        final List<Person> cast = new ArrayList<>();
        List<Title> similar = new ArrayList<>();
        List<Provider> provs = new ArrayList<>();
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

    /** Ponte do Lisinho no Vercel: busca no TMDB com a chave do projeto, guardada só no painel do Vercel. */
    static final String TMDB_PROXY = "https://lisinho.vercel.app/api/tmdb?path=";

    private static String tmdb(String path) throws Exception {
        return Net.text(TMDB_PROXY + URLEncoder.encode(path, "UTF-8"), null);
    }

    static String fetchTrending(Net.Store st) throws Exception {
        String s = tmdb("trending/all/week");
        st.write("trending", s);
        return s;
    }

    static String fetchCinema(Net.Store st) throws Exception {
        String s = tmdb("movie/now_playing?region=BR");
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
            t.original = o.optString("original_title", o.optString("original_name"));
            t.overview = o.optString("overview");
            t.poster = o.optString("poster_path");
            t.backdrop = o.isNull("backdrop_path") ? null : o.optString("backdrop_path");
            String date = o.optString("release_date", o.optString("first_air_date", ""));
            t.year = date.length() >= 4 ? date.substring(0, 4) : date;
            t.rating = o.optDouble("vote_average", 0);
            JSONArray g = o.optJSONArray("genre_ids");
            if (g != null) for (int k = 0; k < g.length(); k++) t.genres.add(g.optInt(k));
            list.add(t);
        }
        return list;
    }

    static String rating(Title t) { return t.rating > 0 ? String.format(new Locale("pt", "BR"), "%.1f", t.rating) : ""; }

    static String genres(Title t) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (int id : t.genres) {
            String g = genreName(id);
            if (g == null || n == 2) continue;
            sb.append(n++ == 0 ? g : " e " + g.toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }

    static String duration(Ficha f) {
        if (f == null) return "";
        if (f.seasons > 0) return f.seasons + (f.seasons > 1 ? " temporadas" : " temporada");
        int m = f.runtime;
        if (m <= 0) return "";
        return m < 60 ? m + " min" : m / 60 + "h" + (m % 60 > 0 ? String.format(Locale.US, "%02d", m % 60) : "");
    }

    private static final String[][] BRANDS = {{"paramount", "Paramount+"}, {"netflix", "Netflix"}, {"disney", "Disney+"},
            {"\\bmax\\b|hbo", "HBO Max"}, {"globoplay", "Globoplay"}, {"apple tv", "Apple TV+"}, {"prime video", "Prime Video"},
            {"telecine", "Telecine"}, {"claro", "Claro tv+"}, {"crunchyroll", "Crunchyroll"}, {"looke", "Looke"}, {"mubi", "MUBI"},
            {"universal", "Universal+"}};

    /** Junta "Paramount Plus Premium", "Paramount+ Amazon Channel"... em um só. */
    static List<Provider> mergeProviders(JSONArray list) {
        List<Provider> out = new ArrayList<>();
        java.util.Map<String, Provider> by = new java.util.HashMap<>();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            String raw = o.optString("provider_name"), low = raw.toLowerCase(Locale.ROOT), logo = o.isNull("logo_path") ? null : o.optString("logo_path");
            String via = low.contains("amazon channel") ? "Prime Video" : low.contains("apple tv channel") ? "Apple TV" : "";
            String base = raw.replaceAll("(?i)\\s*(amazon|apple tv|roku|claro)\\s+channel\\s*$", "")
                    .replaceAll("(?i)\\s*(standard|basic|premium|b[aá]sico|padr[aã]o)?\\s*(with ads|com an[uú]ncios)\\s*$", "").trim();
            for (String[] b : BRANDS) if (java.util.regex.Pattern.compile("(?i)" + b[0]).matcher(base).find()) { base = b[1]; break; }
            Provider had = by.get(base);
            if (had != null) { if (via.isEmpty()) { had.via = ""; if (logo != null) had.logo = logo; } continue; }
            Provider p = new Provider();
            p.name = base; p.via = via; p.logo = logo;
            by.put(base, p);
            out.add(p);
        }
        return out;
    }

    static final java.util.Map<String, Ficha> FICHAS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Busca a ficha (fora da thread da tela). A ponte antiga só sabe responder "onde assistir": cai para ela. */
    static Ficha ficha(Title t) {
        Ficha f = FICHAS.get(t.key());
        if (f != null) return f;
        f = new Ficha();
        try {
            JSONObject d = new JSONObject(tmdb(t.type + "/" + t.id));
            f.runtime = d.optInt("runtime"); f.seasons = d.optInt("seasons"); f.age = Sports.str(d, "age");
            JSONObject lg = d.optJSONObject("logo");
            if (lg != null && !lg.isNull("path")) { f.logo = lg.optString("path"); f.ratio = lg.optDouble("ratio", 2.5); }
            if (!d.isNull("trailer")) f.trailer = d.optString("trailer");
            JSONArray c = d.optJSONArray("cast");
            for (int i = 0; c != null && i < c.length(); i++) {
                JSONObject o = c.getJSONObject(i);
                Person p = new Person();
                p.name = Sports.str(o, "name"); p.photo = o.isNull("photo") ? null : o.optString("photo");
                p.role = Sports.str(o, "role").replaceAll("\\s*\\(.*?\\)", "").split(" / ")[0];
                if (!p.name.isEmpty()) f.cast.add(p);
            }
            JSONArray s = d.optJSONArray("similar");
            if (s != null) f.similar = parseTitles(new JSONObject().put("results", s).toString(), t.type);
            f.provs = mergeProviders(d.optJSONArray("providers"));
        } catch (Exception novo) {
            f = new Ficha();
            try {
                JSONObject br = new JSONObject(tmdb(t.type + "/" + t.id + "/watch/providers")).getJSONObject("results").optJSONObject("BR");
                if (br != null) f.provs = mergeProviders(br.optJSONArray("flatrate"));
            } catch (Exception e) { f.failed = true; return f; }
        }
        FICHAS.put(t.key(), f);
        return f;
    }

    // ================================================================ NOTÍCIAS (g1)

    static final String[][] SECTIONS = {{"", "Principais"}, {"brasil/", "Brasil"}, {"economia/", "Economia"}, {"politica/", "Política"},
            {"tecnologia/", "Tecnologia"}, {"pop-arte/", "Pop e arte"}, {"mundo/", "Mundo"}, {"ciencia/", "Ciência"}, {"saude/", "Saúde"}};
    private static final String UF = " ac=Acre al=Alagoas ap=Amapá am=Amazonas ba=Bahia ce=Ceará df=Distrito_Federal es=Espírito_Santo go=Goiás"
            + " ma=Maranhão mt=Mato_Grosso ms=Mato_Grosso_do_Sul mg=Minas_Gerais pa=Pará pb=Paraíba pr=Paraná pe=Pernambuco pi=Piauí"
            + " rj=Rio_de_Janeiro rn=Rio_Grande_do_Norte rs=Rio_Grande_do_Sul ro=Rondônia rr=Roraima sc=Santa_Catarina sp=São_Paulo se=Sergipe to=Tocantins ";

    static final class News { String t = "", s = "", link = "", img = "", p = ""; long d; String by() { return p + (d > 0 ? ", " + ago(d) : ""); } }

    static String ago(long ms) {
        long m = Math.round((System.currentTimeMillis() - ms) / 60000.0);
        return m < 2 ? "agora" : m < 60 ? "há " + m + " min" : m < 1440 ? "há " + Math.round(m / 60.0) + "h" : "há " + Math.round(m / 1440.0) + (m < 2160 ? " dia" : " dias");
    }

    /** Resultado de loteria, listas de vídeos e resumos de telejornal não entram. */
    static boolean boring(String t) {
        String s = t.toLowerCase(new Locale("pt", "BR"));
        if (s.matches("(v[ií]deos?\\b|resum[aã]o|assista|ao vivo).*")) return true;
        return s.matches(".*(mega[- ]sena|quina|lotof[aá]cil|lotomania|dupla sena|timemania|dia de sorte|super sete|milion[aá]ria|loteca|loterias?).*")
                && s.matches(".*(resultado|concurso|n[uú]meros sorteados).*");
    }

    static String place(String link) {
        String p = link.replaceFirst("^https?://[^/]+/", "").split("/")[0];
        int i = UF.indexOf(" " + p + "=");
        if (i >= 0) return UF.substring(i + p.length() + 2, UF.indexOf(' ', i + 1)).replace('_', ' ');
        for (String[] s : SECTIONS) if (s[0].equals(p + "/")) return s[1];
        StringBuilder sb = new StringBuilder();
        for (String w : p.split("-")) sb.append(sb.length() > 0 ? " " : "").append(w.length() > 2 ? cap(w) : w);
        return sb.toString();
    }

    static List<News> fetchNews(Net.Store st, String section) throws Exception {
        List<News> n = parseNews(Net.text("https://g1.globo.com/rss/g1/" + section, null));
        if (n.isEmpty()) throw new Exception("g1 vazio");
        JSONArray a = new JSONArray();
        for (News x : n) a.put(new JSONObject().put("t", x.t).put("s", x.s).put("link", x.link).put("img", x.img).put("p", x.p).put("d", x.d));
        st.write("news2", a.toString());
        return n;
    }
    static List<News> readNews(String s) throws Exception {
        List<News> out = new ArrayList<>();
        JSONArray a = new JSONArray(s);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            News n = new News();
            n.t = o.optString("t"); n.s = o.optString("s"); n.link = o.optString("link"); n.img = o.optString("img"); n.p = o.optString("p"); n.d = o.optLong("d");
            out.add(n);
        }
        return out;
    }

    static List<News> parseNews(String xml) throws Exception {
        List<News> with = new ArrayList<>(), without = new ArrayList<>();
        XmlPullParser p = Xml.newPullParser();
        p.setInput(new StringReader(xml));
        SimpleDateFormat rfc = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US);
        News n = null;
        for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT && with.size() + without.size() < 14; ev = p.next()) {
            String tag = p.getName();
            if (ev == XmlPullParser.START_TAG) {
                if ("item".equals(tag)) n = new News();
                else if (n == null) continue;
                else if ("title".equals(tag)) n.t = p.nextText().trim().replaceAll("(?i)\\s*;?\\s*V[IÍ]DEO$", "");
                else if ("link".equals(tag)) n.link = p.nextText().trim();
                else if ("subtitle".equals(tag) || "atom:subtitle".equals(tag)) n.s = p.nextText().trim().replaceFirst("^[a-z0-9]+(-[a-z0-9]+){3,}\\s+", "");   // o g1 às vezes deixa o endereço da matéria no começo
                else if ("pubDate".equals(tag)) { try { n.d = rfc.parse(p.nextText().trim()).getTime(); } catch (java.text.ParseException ignored) { } }
                else if (("content".equals(tag) || "media:content".equals(tag)) && n.img.isEmpty() && p.getAttributeValue(null, "url") != null) n.img = p.getAttributeValue(null, "url");
            } else if (ev == XmlPullParser.END_TAG && "item".equals(tag) && n != null) {
                if (!n.t.isEmpty() && !n.link.isEmpty() && !boring(n.t)) { n.p = place(n.link); (n.img.isEmpty() ? without : with).add(n); }
                n = null;
            }
        }
        with.addAll(without);   // com foto primeiro: é o que dá cara para a fileira
        return with;
    }
}
