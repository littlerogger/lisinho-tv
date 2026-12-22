package com.lisinho.fire;

import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * Descanso de tela do Lisinho: artes de filmes, hora grande, clima e o jogo que está rolando.
 * Segura a tela ligada por 1 hora; depois disso o Fire TV volta a mandar (descanso dele e desligamento).
 */
final class Ambient {
    static final int[] DX = {0, 14, 28, 14, 0, -14, -28, -14}, DY = {0, -10, 0, 10, 20, 10, 0, -10};

    final MainActivity a;
    final Kit k;
    final FrameLayout el;
    final ImageView[] pic = new ImageView[2];
    final TextView clock, date, deg;
    final LinearLayout sub, side;
    final List<Data.Title> pool;
    final long since = System.currentTimeMillis();
    int top, n, i;
    View wIcon;

    Ambient(MainActivity a) {
        this.a = a;
        k = a.k;
        el = new FrameLayout(a);
        el.setBackgroundColor(0xFF000000);
        for (int x = 0; x < 2; x++) { pic[x] = k.image(ImageView.ScaleType.CENTER_CROP); pic[x].setAlpha(0f); el.addView(pic[x], new FrameLayout.LayoutParams(-1, -1)); }
        el.addView(k.fill(k.shade(new Kit.Grad(270, new int[]{0xE605070C, 0x0005070C}, new float[]{0, .54f}))), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout l = k.atBottom(el, k.vbox(), 96, 84);
        clock = k.add(l, k.shadow(k.text("", 250, Kit.TEXT, k.c5)), 0);
        sub = k.add(l, k.hbox(), 0, -2, 46, 0);
        date = k.add(sub, k.text("", 34, Kit.TEXT, k.b5), 0);
        deg = k.text("", 34, Kit.TEXT, k.b5);
        side = k.vbox();
        side.setGravity(Gravity.END);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, k.px(96), k.px(84));
        el.addView(side, lp);
        pool = a.heroPool();
        if (a.moviesOn()) for (Data.Title t : a.cinemaOnly()) if (t.backdrop != null && pool.size() < 14) pool.add(t);
        i = pool.isEmpty() ? 0 : (int) (Math.random() * pool.size());
        el.setOnClickListener(v -> a.closeAmbient());
    }

    void start() {
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ((FrameLayout) a.overBox.getParent()).addView(el, new FrameLayout.LayoutParams(-1, -1));
        el.setAlpha(0);
        el.animate().alpha(1).setDuration(900).start();
        tick();
        art();
    }
    void stop() {
        a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        el.animate().cancel();
        ((FrameLayout) a.overBox.getParent()).removeView(el);
    }

    /** Chamado a cada 10 s pelo relógio da tela inicial. */
    void step() {
        tick();
        if (++n % 4 == 0) art();
        if (System.currentTimeMillis() - since > MainActivity.HOUR) a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    void tick() {
        Date d = new Date();
        clock.setText(new SimpleDateFormat("HH:mm", a.ptBR).format(d));
        date.setText(Data.cap(new SimpleDateFormat("EEEE, d 'de' MMMM", a.ptBR).format(d)));
        if (wIcon != null) { sub.removeView(wIcon); sub.removeView(deg); wIcon = null; }
        if (a.weather != null && a.on("weather")) {
            org.json.JSONObject c = a.weather.optJSONObject("current");
            wIcon = k.add(sub, k.wicon(Data.iconName(c.optInt("weather_code"), c.optInt("is_day", 1) == 1), 46), 40);
            deg.setText(Math.round(c.optDouble("temperature_2m")) + "° em " + a.weather.optString("_city"));
            k.add(sub, deg, 16);
        }
        // anda alguns pixels por minuto para não marcar a tela
        int m = Calendar.getInstance().get(Calendar.MINUTE) % 8;
        for (View v : new View[]{(View) clock.getParent(), side}) { v.setTranslationX(k.px(DX[m])); v.setTranslationY(k.px(DY[m])); }
    }

    void art() {
        final Data.Title t = pool.isEmpty() ? null : pool.get(i++ % pool.size());
        side.removeAllViews();
        List<Sports.Match> live = new ArrayList<>();
        for (Sports.Match m : a.football) if (m.live()) live.add(m);
        for (Sports.Match m : a.nba) if (m.live()) live.add(m);
        Sports.sort(live);
        if (!live.isEmpty()) {
            Sports.Match m = live.get(0);
            Sports.Sides s = Sports.sides(m);
            LinearLayout g = k.add(side, k.hbox(), 0);
            k.add(g, a.cards.logo(s.a, 120), 0, 72, 72, 0);
            k.add(g, k.text(s.a.score() + " x " + s.b.score(), 76, Kit.TEXT, k.c7), 22);
            k.add(g, a.cards.logo(s.b, 120), 22, 72, 72, 0);
            k.add(side, k.text(Sports.status(m) + ", " + m.league, 26, 0xFFE4E8EF, k.b5), 6);
        }
        if (t == null) return;
        k.add(side, k.text("Na tela: " + t.title, 24, 0xFFC9D0DB, k.b5), 24);
        Img.get(Data.IMG + "w1280" + t.backdrop, 1280, 720, true, b -> {
            if (b == null || a.ambient != Ambient.this) return;
            final ImageView old = pic[top], now = pic[top = 1 - top];
            now.setImageBitmap(b);
            now.animate().alpha(1).setDuration(1800).start();
            old.animate().alpha(0).setDuration(1800).withEndAction(() -> old.setImageDrawable(null)).start();
        });
    }
}
