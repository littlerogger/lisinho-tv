package com.lisinho.fire;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Os cartões das fileiras: app, pôster, jogo, notícia e chuva, mais os botões. */
final class Cards {
    final MainActivity a;
    final Kit k;

    Cards(MainActivity a) { this.a = a; k = a.k; }

    // ================================================================ botões e linhas de dados

    Card button(String icon, String label, String key, Runnable act) {
        Card c = new Card(k, Card.BUTTON, 14);
        c.key = key;
        c.act = act;
        LinearLayout b = k.hbox();
        b.setPadding(k.px(30), 0, k.px(30), 0);
        if (icon != null) k.add(b, k.icon(icon, 28, Kit.TEXT), 0);
        TextView t = k.text(label, 27, Kit.TEXT, k.b6);
        t.setSingleLine(true);
        k.add(b, t, icon == null ? 0 : 14);
        c.addView(b, new FrameLayout.LayoutParams(-2, k.px(68)));
        c.setLayoutParams(new ViewGroup.LayoutParams(-2, k.px(68)));
        return c;
    }
    /** Botão "Assistir no …" com o ícone do próprio app instalado, como os logos de "Assista em". */
    Card appButton(String pkg, String label, String key, Runnable act) {
        Card c = button("play", label, key, act);
        try {
            ImageView iv = k.image(ImageView.ScaleType.CENTER_CROP);
            Drawable d = a.getPackageManager().getApplicationIcon(pkg);
            iv.setImageDrawable(d);
            // ícone largo (Prime Video): o quadrado cortaria o nome, então o espaço acompanha o formato
            int w = d.getIntrinsicWidth(), h = d.getIntrinsicHeight();
            float wide = w > h && h > 0 ? Math.min(2f, w / (float) h) : 1f;
            iv.setBackground(k.round(Kit.TILE, 10));
            iv.setClipToOutline(true);
            LinearLayout b = (LinearLayout) c.getChildAt(0);
            b.removeViewAt(0);
            b.addView(iv, 0, new LinearLayout.LayoutParams(k.px(Math.round(46 * wide)), k.px(46)));
            b.setPadding(k.px(14), 0, k.px(30), 0);
        } catch (Exception ignored) { /* sem ícone: fica o triângulo */ }
        return c;
    }
    Card rtvButton(final Data.Title t) { return appButton(MainActivity.RTV, "Assistir no RTV", "b:rtv", () -> a.openInRtv(t)); }
    /** Troca o ícone e o texto de um botão sem perder o foco. */
    void relabel(Card c, String icon, String label) {
        Card n = button(icon, label, c.key, null);
        View b = n.getChildAt(0);
        n.removeAllViews();
        c.removeAllViews();
        c.addView(b);
        if (c.marked) c.mark(true);
    }

    Card listButton(final Data.Title t) {
        final boolean is = MainActivity.has(a.myList, t);
        final Card c = button(is ? "check" : "plus", is ? "Na minha lista" : "Minha lista", "b:lista", null);
        c.act = () -> { boolean now = a.toggleList(t); relabel(c, now ? "check" : "plus", now ? "Na minha lista" : "Minha lista"); };
        return c;
    }

    static int ageColor(String s) {
        switch (s) {
            case "L": return 0xFF0F9D58;
            case "10": return 0xFF1976D2;
            case "12": return 0xFFD3A000;
            case "14": return 0xFFE67817;
            case "16": return 0xFFD32F2F;
            default: return 0xFF1A1A1A;
        }
    }

    /** Linha de dados: nota, classificação, ano, duração, gênero e selo. */
    LinearLayout meta(Data.Title t, Data.Ficha f, String badge) {
        LinearLayout m = k.hbox();
        if (t.rating > 0) {
            k.add(m, k.icon("star", 26, Kit.GOLD), 0);
            k.add(m, k.text(Data.rating(t), 26, Kit.GOLD, k.b6), 8);
        }
        if (f != null && !f.age.isEmpty()) {
            TextView g = k.text(f.age, 24, 0xFFFFFFFF, k.b6);
            g.setGravity(Gravity.CENTER);
            g.setBackground(k.round(ageColor(f.age), 6));
            g.setMinWidth(k.px(38));
            g.setPadding(k.px(6), 0, k.px(6), k.px(1));
            k.add(m, g, 22, -2, 36, 0);
        }
        String when = "tv".equals(t.type) ? "Série" + (t.year.isEmpty() ? "" : ", " + t.year) : t.year;
        for (String s : new String[]{when, Data.duration(f), Data.genres(t)})
            if (!s.isEmpty()) k.add(m, k.text(s, 26, 0xFFDFE4EC, k.b5), 22);
        if (!badge.isEmpty()) k.add(m, k.pill(badge, 24, 0x29FFFFFF), 22);
        return m;
    }

    LinearLayout provider(Data.Provider p, float size) {
        LinearLayout l = k.hbox();
        if (p.logo != null) k.add(l, k.rounded(Data.IMG + "w92" + p.logo, size, size, size * .22f), 0);
        k.add(l, k.text(p.label(), 26, Kit.TEXT, k.b5), 12);
        return l;
    }

    // ================================================================ apps

    /** Banner do app (16:9), como na loja; app sem banner mostra o ícone e o nome. */
    Card app(final MainActivity.App app, float w, float h, String prefix) {
        Card c = new Card(k, Card.RING, 18);
        c.key = prefix + app.pkg;
        FrameLayout b = c.body(w, h);
        ImageView iv = k.image(app.banner ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        iv.setImageDrawable(app.img);
        if (app.banner) b.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        else {
            LinearLayout v = k.vbox();
            v.setGravity(Gravity.CENTER);
            k.add(v, iv, 0, h * .44f, h * .44f, 0);
            TextView t = Kit.lines(k.text(app.label, 22, Kit.TEXT, k.b6), 1);
            t.setGravity(Gravity.CENTER);
            t.setPadding(k.px(10), 0, k.px(10), 0);
            k.add(v, t, 10, -1, -2, 0);
            b.addView(v, new FrameLayout.LayoutParams(-1, -1));
        }
        c.setContentDescription(app.label);
        c.act = () -> a.launch(app);
        c.hold = () -> new Ajustes(a).appMenu(app);
        return c;
    }

    // ================================================================ pôster

    /** Número grande vazado do Top 10. */
    final class Num extends View {
        final String s;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Num(String s) {
            super(a);
            this.s = s;
            p.setTypeface(k.c7);
            p.setTextSize(k.px(330));
            p.setLetterSpacing(-.06f);
            p.setStrokeWidth(k.px(5));
            p.setTextAlign(Paint.Align.RIGHT);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        @Override protected void onDraw(Canvas c) {
            float x = getWidth() + k.px(4), y = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xCC0B0F17);
            c.drawText(s, x, y, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(0x99FFFFFF);
            c.drawText(s, x, y, p);
        }
    }

    /** Pôster que se abre: em foco, vira a cena do filme com o nome. n = lugar no Top 10 (0 = sem número). */
    Card poster(final Data.Title t, final int n) {
        final Card c = new Card(k, Card.RING, 14);
        c.key = "m:" + t.key();
        c.info = t;
        c.act = () -> new Detail(a, t).show();
        c.setContentDescription(t.title);
        LinearLayout row = k.hbox();
        row.setGravity(Gravity.BOTTOM);
        final View num = n > 0 ? k.add(row, new Num(String.valueOf(n)), 0, n > 9 ? 258 : 146, 240, 0) : null;
        final FrameLayout pic = new FrameLayout(a);
        pic.setBackground(k.round(Kit.TILE, 14));
        pic.setClipToOutline(true);
        k.add(row, pic, n > 0 ? -8 : 0, 214, 321, 0);
        c.addView(row, new FrameLayout.LayoutParams(-2, -2));
        c.ringOn = pic;
        final ImageView iv = k.at(pic, k.image(ImageView.ScaleType.CENTER_CROP), 0, 0, 214, 321);
        Img.load(iv, Data.IMG + "w342" + t.poster, k.px(214), k.px(321), false);
        if (t.backdrop == null) return c;

        final FrameLayout wide = k.at(pic, a.flat(), 0, 0, 571, 321);
        wide.setVisibility(View.GONE);
        c.onMark = () -> {
            if (wide.getChildCount() == 0) {   // a cena só é baixada quando o pôster recebe o foco
                ImageView sc = k.at(wide, k.image(ImageView.ScaleType.CENTER_CROP), 0, 0, 571, 321);
                Img.load(sc, Data.IMG + "w780" + t.backdrop, k.px(571), k.px(321), false, true);
                wide.addView(k.fill(new Kit.Grad(270, new int[]{0xD9000000, 0}, new float[]{0, .6f})), new FrameLayout.LayoutParams(-1, -1));
                LinearLayout tx = k.vbox();
                k.add(tx, Kit.lines(k.text(t.title, 46, Kit.TEXT, k.c7), 2), 0);
                k.add(tx, k.text(n > 0 ? n + "º lugar na semana" : ("tv".equals(t.type) ? "Série" : "Filme") + (t.year.isEmpty() ? "" : ", " + t.year), 24, 0xFFE2E6ED, k.b5), 4);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.px(523), -2, Gravity.BOTTOM);
                lp.setMargins(k.px(24), 0, 0, k.px(18));
                wide.addView(tx, lp);
            }
            wide.setVisibility(View.VISIBLE);
            wide.setAlpha(0);
            wide.animate().alpha(1).setDuration(240).start();
            pic.getLayoutParams().width = k.px(571);
            pic.requestLayout();
            if (num != null) { num.setVisibility(View.GONE); ((LinearLayout.LayoutParams) pic.getLayoutParams()).leftMargin = 0; }
        };
        c.onUnmark = () -> {
            wide.animate().cancel();
            wide.setVisibility(View.GONE);
            pic.getLayoutParams().width = k.px(214);
            pic.requestLayout();
            if (num != null) { num.setVisibility(View.VISIBLE); ((LinearLayout.LayoutParams) pic.getLayoutParams()).leftMargin = k.px(-8); }
        };
        return c;
    }

    // ================================================================ jogo

    ImageView logo(Sports.Team t, int size) {
        ImageView v = k.image(ImageView.ScaleType.FIT_CENTER);
        if (!t.logo.isEmpty()) Img.load(v, Sports.esp(t.logo, size, size), size, size, true);
        else v.setImageDrawable(new Initials(t.name, k.c7));
        return v;
    }

    /** Escudo reserva: as iniciais do time, quando a ESPN não tem o escudo. */
    static final class Initials extends Drawable {
        final String s;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Initials(String name, android.graphics.Typeface f) {
            String[] w = name.replaceAll("\\b.{1,2}\\b", " ").trim().split("[\\s-]+");
            s = (w.length > 1 ? w[0].substring(0, 1) + w[w.length - 1].substring(0, 1) : name.substring(0, Math.min(2, name.length()))).toUpperCase();
            p.setTypeface(f);
            p.setTextAlign(Paint.Align.CENTER);
        }
        @Override public int getIntrinsicWidth() { return 200; }
        @Override public int getIntrinsicHeight() { return 200; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float r = b.width() / 2f;
            p.setColor(0x33FFFFFF);
            c.drawCircle(b.exactCenterX(), b.exactCenterY(), r * .92f, p);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(r * .9f);
            c.drawText(s, b.exactCenterX(), b.exactCenterY() + r * .32f, p);
        }
        @Override public void setAlpha(int x) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** As cores dos dois times, separadas na diagonal. */
    static final class Split extends Drawable {
        final int[] ca, cb;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path l = new Path();
        Split(int[] ca, int[] cb) { this.ca = ca; this.cb = cb; }
        @Override protected void onBoundsChange(Rect b) {
            float w = b.width(), h = b.height();
            p.setShader(new LinearGradient(0, 0, w * .6f, h, Sports.css(ca, 1), Sports.css(Sports.dim(ca, .55), 1), Shader.TileMode.CLAMP));
            q.setShader(new LinearGradient(w, 0, w * .4f, h, Sports.css(cb, 1), Sports.css(Sports.dim(cb, .55), 1), Shader.TileMode.CLAMP));
            l.reset();
            l.moveTo(0, 0);
            l.lineTo(w * .54f, 0);
            l.lineTo(w * .46f, h);
            l.lineTo(0, h);
            l.close();
        }
        @Override public void draw(Canvas c) { c.drawRect(getBounds(), q); c.drawPath(l, p); }
        @Override public void setAlpha(int x) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** tall = versão maior do futebol, para a fileira "Agora". */
    Card game(final Sports.Match m, boolean tall) {
        Sports.Sides s = Sports.sides(m);
        Card c = new Card(k, Card.RING, 18);
        c.key = "g:" + m.id;
        c.info = m;
        c.act = () -> new Game(a, m).show();
        c.setContentDescription(Sports.score(m) + ", " + Sports.status(m));
        boolean big = m.nba || tall, started = !m.pre();
        float w = big ? 468 : 400, h = big ? 286 : 216;
        FrameLayout b = c.body(w, h);
        b.addView(k.fill(new Split(s.ca, s.cb)), new FrameLayout.LayoutParams(-1, -1));
        if (m.nba) {
            for (int i = 0; i < 2; i++) {
                ImageView wm = logo(i == 0 ? s.a : s.b, 200);
                FrameLayout box = a.flat();   // o Img anima a transparência da imagem; a do quadro fica fixa
                box.setAlpha(.22f);
                box.addView(wm);
                k.at(b, box, i == 0 ? -56 : 284, -26, 240, 240);
            }
            if (s.a.star != null && s.b.star != null) for (int i = 0; i < 2; i++) {
                String u = (i == 0 ? s.a : s.b).star.h;
                if (u.isEmpty()) continue;
                ImageView hd = k.at(b, k.image(ImageView.ScaleType.FIT_CENTER), i == 0 ? -16 : 324, 93, 160, 117);
                Img.load(hd, Sports.esp(u, 260, 190), 260, 190, true);
            }
        }
        if (!m.nba || !started) for (int i = 0; i < 2; i++) {
            float z = m.nba ? 78 : tall ? 118 : 96, x = m.nba ? 142 : 22, y = m.nba ? 86 : tall ? 68 : 56;
            k.at(b, logo(i == 0 ? s.a : s.b, 200), i == 0 ? x : w - x - z, y, z, z);
        }
        if (started) for (int i = 0; i < 2; i++) {
            Sports.Team t = i == 0 ? s.a : s.b, o = i == 0 ? s.b : s.a;
            float z = m.nba ? 106 : 90, x = m.nba ? 122 : tall ? 142 : 110;
            TextView v = k.shadow(k.text(String.valueOf(t.score()), m.nba ? 80 : tall ? 92 : 76, Kit.TEXT, k.c7));
            v.setGravity(Gravity.CENTER);
            v.setSingleLine(true);
            if (m.post() && t.score() < o.score()) v.setAlpha(.55f);
            k.at(b, v, i == 0 ? x : w - x - z, m.nba ? 74 : tall ? 74 : 54, z, -2);
        }
        TextView st = k.pill(Sports.status(m), 23, m.live() ? Kit.LIVE : 0xC706080D);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL);
        lp.topMargin = k.px(14);
        b.addView(st, lp);

        FrameLayout f = new FrameLayout(a);
        f.setBackgroundColor(0xD106080D);
        f.setPadding(k.px(18), k.px(9), k.px(18), k.px(11));
        for (int i = 0; i < 2; i++) {
            Sports.Team t = i == 0 ? s.a : s.b;
            LinearLayout v = k.vbox(), n = k.hbox();
            v.setGravity(i == 0 ? Gravity.START : Gravity.END);
            if (Sports.isMine(t)) k.add(n, k.icon("star", 20, Kit.GOLD), 0);
            TextView name = Kit.lines(k.text(t.name, 23, Kit.TEXT, k.b6), 1);
            name.setMaxWidth(k.px(w * .42f));
            k.add(n, name, Sports.isMine(t) ? 7 : 0);
            k.add(v, n, 0);
            if (m.nba && t.star != null) k.add(v, k.text(t.star.n + " " + t.star.v, 22, Kit.MUTED, k.b5), 1);
            f.addView(v, new FrameLayout.LayoutParams(-2, -2, i == 0 ? Gravity.START : Gravity.END));
        }
        b.addView(f, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        if (tall && !m.nba) {
            TextView l = k.shadow(Kit.lines(k.text(m.league, 22, Kit.TEXT, k.b5), 1));
            l.setGravity(Gravity.CENTER);
            k.at(b, l, 60, 200, w - 120, -2);
        }
        return c;
    }

    // ================================================================ notícias e chuva

    FrameLayout photo(String url, float w, float h, float r) {
        FrameLayout f = new FrameLayout(a);
        f.setBackground(k.round(0xFF1B263B, r));
        f.setClipToOutline(true);
        f.setLayoutParams(new LinearLayout.LayoutParams(k.px(w), k.px(h)));
        if (url.isEmpty()) { k.at(f, k.g1(), 20, 18, -2, -2); return f; }
        ImageView iv = k.image(ImageView.ScaleType.CENTER_CROP);
        f.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        Img.load(iv, url, k.px(w), k.px(h), false);
        return f;
    }

    Card news(final Data.News n) {
        Card c = new Card(k, Card.RING, 16);
        c.key = "w:" + n.link;
        c.info = n;
        c.act = () -> new NewsView(a, n).show();
        LinearLayout v = k.vbox();
        c.ringOn = k.add(v, photo(n.img, 416, 234, 16), 0);
        k.add(v, Kit.lines(k.text(n.by(), 22, Kit.MUTED, k.b5), 1), 14);
        k.add(v, Kit.lines(k.text(n.t, 26, Kit.TEXT, k.b6), 3), 2);
        c.addView(v, new FrameLayout.LayoutParams(k.px(416), k.px(368)));
        return c;
    }

    /** Versão com o texto em cima da foto, para a fileira "Agora". */
    Card newsTile(final Data.News n) {
        Card c = new Card(k, Card.RING, 18);
        c.key = "w:" + n.link;
        c.info = n;
        c.act = () -> new NewsView(a, n).show();
        FrameLayout b = c.body(468, 286);
        b.addView(photo(n.img, 468, 286, 0), new FrameLayout.LayoutParams(-1, -1));
        b.addView(k.fill(new Kit.Grad(270, new int[]{0xF206080D, 0xE006080D, 0x0006080D}, new float[]{0, .3f, .75f})), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout v = k.vbox();
        k.add(v, k.text(n.p, 22, Kit.SOFT, k.b5), 0);
        k.add(v, Kit.lines(k.text(n.t, 26, Kit.TEXT, k.b6), 3), 2);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.px(428), -2, Gravity.BOTTOM);
        lp.setMargins(k.px(20), 0, 0, k.px(16));
        b.addView(v, lp);
        return c;
    }

    Card rain(Data.Hour r) {
        Card c = new Card(k, Card.RING, 18);
        c.key = "rain";
        c.info = new String[]{"Chuva por volta das " + r.h + "h", "Chance de " + r.rain + "% em " + a.weather.optString("_city") + ". Aperte OK para ver a previsão da semana."};
        c.act = () -> new Weather(a).show();
        FrameLayout b = c.body(286, 286);
        b.setBackground(k.round(0xFF22395A, 18));
        k.at(b, k.wicon(Data.iconName(r.code, r.day), 110), 26, 26, 110, 110);
        LinearLayout v = k.vbox();
        k.add(v, k.text("Chuva às " + r.h + "h", 42, Kit.TEXT, k.c6), 0);
        k.add(v, k.text(r.rain + "% de chance", 24, Kit.SOFT, k.b5), 4);
        k.atBottom(b, v, 26, 24);
        return c;
    }
}
