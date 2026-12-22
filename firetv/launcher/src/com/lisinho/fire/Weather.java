package com.lisinho.fire;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/** Previsão completa: agora, próximas horas, 7 dias, sol, vento e índice UV. */
final class Weather extends Over {
    Weather(MainActivity a) { super(a); }

    static int r(JSONArray a, int i) { return a == null ? 0 : (int) Math.round(a.optDouble(i, 0)); }

    @Override void build() {
        el.setBackground(Kit.night());
        JSONObject j = a.weather, c = j.optJSONObject("current"), d = j.optJSONObject("daily");
        int temp = (int) Math.round(c.optDouble("temperature_2m"));

        LinearLayout now = k.at(el, k.hbox(), 96, 50, -2, 220);
        k.add(now, k.wicon(Data.iconName(c.optInt("weather_code"), c.optInt("is_day", 1) == 1), 190), 0);
        k.add(now, k.text(temp + "°", 190, Kit.TEXT, k.c5), 36);
        LinearLayout tx = k.add(now, k.vbox(), 44);
        String w = Data.describe(c.optInt("weather_code"));
        k.add(tx, k.text(w.isEmpty() ? "Agora" : w, 58, Kit.TEXT, k.c6), 0);
        k.add(tx, k.text(j.optString("_city") + ", sensação de " + Math.round(c.optDouble("apparent_temperature")) + "°, umidade de " + c.optInt("relative_humidity_2m") + "%", 28, Kit.SOFT, k.b5), 6);

        List<Data.Hour> hs = Data.nextHours(j, 13);
        if (!hs.isEmpty()) {
            LinearLayout h = k.hbox();
            h.setBackground(k.round(0x0FFFFFFF, 18));
            h.setPadding(k.px(24), 0, k.px(24), 0);
            hs.get(0).t = temp;   // "Agora" igual ao número grande
            for (int i = 0; i < hs.size(); i++) {
                Data.Hour x = hs.get(i);
                LinearLayout v = k.vbox();
                v.setGravity(Gravity.CENTER_HORIZONTAL);
                k.add(v, k.text(i == 0 ? "Agora" : String.format(Locale.US, "%02dh", x.h), 24, Kit.MUTED, k.b5), 0);
                k.add(v, k.wicon(Data.iconName(x.code, x.day), 52), 8);
                k.add(v, k.text(x.t + "°", 40, Kit.TEXT, k.c6), 6);
                TextView rn = k.text(x.rain + "%", 24, Kit.SKY, k.b5);
                if (x.rain < 20) rn.setAlpha(.45f);
                k.add(v, rn, 2);
                k.add(h, v, 0, 0, -2, 1);
            }
            k.at(el, h, 96, 292, 1728, 230);
        }

        JSONArray t = d.optJSONArray("time"), mx = d.optJSONArray("temperature_2m_max"), mn = d.optJSONArray("temperature_2m_min"), pr = d.optJSONArray("precipitation_probability_max");
        int lo = 99, hi = -99, n = t == null ? 0 : t.length();
        for (int i = 0; i < n; i++) { lo = Math.min(lo, r(mn, i)); hi = Math.max(hi, r(mx, i)); }
        LinearLayout days = k.at(el, k.vbox(), 96, 556, 1130, -2);
        for (int i = 0; i < n; i++) {
            LinearLayout l = k.add(days, k.hbox(), 0, -1, 58, 0);
            String name = "Hoje";
            int code = 0;
            try {
                if (i > 0) name = i == 1 ? "Amanhã" : Data.cap(new SimpleDateFormat("EEEE", Sports.BR).format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(t.optString(i))).replace("-feira", ""));
                code = Data.dayIconCode(j, i);
            } catch (Exception ignored) { }
            k.add(l, k.text(name, 28, Kit.TEXT, k.b6), 0, 170, -2, 0);
            k.add(l, k.wicon(Data.iconName(code, true), 46), 0);
            int rain = pr == null ? 0 : pr.optInt(i, 0);
            LinearLayout rn = k.add(l, k.hbox(), 34, 130, -2, 0);
            k.add(rn, k.wicon("w_drop", 24), 0);
            k.add(rn, k.text(rain + "%", 24, Kit.SKY, k.b5), 6);
            if (rain < 20) rn.setAlpha(.45f);
            TextView a1 = k.text(r(mn, i) + "°", 28, Kit.MUTED, k.b5), a2 = k.text(r(mx, i) + "°", 28, Kit.TEXT, k.b6);
            a1.setGravity(Gravity.END);
            k.add(l, a1, 0, 70, -2, 0);
            float span = Math.max(1, hi - lo), W = 566;
            FrameLayout bar = new FrameLayout(a);
            bar.setBackground(k.round(0x1FFFFFFF, 5));
            View f = new View(a);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Kit.SKY, Kit.GOLD});
            g.setCornerRadius(k.px(5));
            f.setBackground(g);
            k.at(bar, f, (r(mn, i) - lo) / span * W, 0, Math.max(10, (r(mx, i) - r(mn, i)) / span * W), 10);
            k.add(l, bar, 24, W, 10, 0);
            k.add(l, a2, 24);
        }

        LinearLayout ex = k.at(el, k.vbox(), 1340, 572, 484, -2);
        JSONArray sr = d.optJSONArray("sunrise"), ss = d.optJSONArray("sunset"), uv = d.optJSONArray("uv_index_max");
        if (sr != null && ss != null && sr.optString(0).length() > 15 && ss.optString(0).length() > 15) {
            fact(ex, "sunrise", "Sol nasce", sr.optString(0).substring(11, 16));
            fact(ex, "sunset", "Sol se põe", ss.optString(0).substring(11, 16));
        }
        if (c.has("wind_speed_10m")) fact(ex, "wind", "Vento", Math.round(c.optDouble("wind_speed_10m")) + " km/h");
        if (uv != null) { int u = r(uv, 0); fact(ex, "star", "Índice UV", u + (u >= 8 ? ", muito alto" : u >= 6 ? ", alto" : u >= 3 ? ", moderado" : ", baixo")); }
        k.atBottom(el, buttons(backButton()), 1340, 56);
    }
    void fact(LinearLayout p, String icon, String name, String v) {
        LinearLayout l = k.add(p, k.hbox(), 0, -1, 84, 0);
        k.add(l, k.icon(icon, 44, Kit.GOLD), 0);
        LinearLayout t = k.add(l, k.vbox(), 24);
        k.add(t, k.text(name, 24, Kit.MUTED, k.b5), 0);
        k.add(t, k.text(v, 30, Kit.TEXT, k.b6), 0);
    }
}
