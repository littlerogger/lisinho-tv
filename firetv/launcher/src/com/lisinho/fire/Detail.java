package com.lisinho.fire;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Set;

/** Detalhe do filme ou da série: arte, logo, duração, elenco, onde assistir, trailer e parecidos. */
final class Detail extends Over {
    final Data.Title t;
    FrameLayout tx, foot;
    Strip similar;
    int slid;
    boolean moved;   // a pessoa já andou pelos botões

    Detail(MainActivity a, Data.Title t) { super(a); this.t = t; }

    @Override void build() {
        ImageView bd = k.atRight(el, k.image(ImageView.ScaleType.CENTER_CROP), 0, 0, 1560, 878);
        Img.load(bd, Data.IMG + "w1280" + (t.backdrop != null ? t.backdrop : t.poster), 1280, 720, true);
        int i = Kit.INK & 0xFFFFFF;
        el.addView(k.fill(k.shade(new Kit.Grad(0, new int[]{Kit.INK, 0xC7000000 | i, 0x0D000000 | i}, new float[]{.187f, .38f, .7f}),
                new Kit.Grad(270, new int[]{Kit.INK, 0xE0000000 | i, i}, new float[]{.187f, .34f, .62f}))), new FrameLayout.LayoutParams(-1, -1));
        tx = k.at(el, k.frame(), 96, 64, 1440, 716);
        foot = k.at(el, k.frame(), 0, 798, -1, 282);
        Data.Ficha f = Data.FICHAS.get(t.key());
        paint(f);
        if (f == null) a.ficha(t, x -> { if (!closed) paint(x); });
    }

    void paint(final Data.Ficha f) {
        boolean top = a.overs.get(a.overs.size() - 1) == this;
        String keep = !moved ? null : a.cur != null && inside(a.cur) ? a.cur.key : last != null ? last.key : null;
        boolean first = a.cur == null;
        tx.removeAllViews();
        LinearLayout b = k.vbox();
        a.titleArt(b, t, f);
        k.add(b, cards.meta(t, f, a.inCinema(t) ? "Nos cinemas" : ""), 18, -2, 44, 0);
        a.over(b, t.overview.isEmpty() ? "Sem sinopse em português." : t.overview, 4);

        LinearLayout pv = k.add(b, k.hbox(), 20, -2, 56, 0);
        if (f == null) k.add(pv, k.text("Procurando onde assistir…", 26, Kit.MUTED, k.b5), 0);
        else if (!f.provs.isEmpty()) {
            k.add(pv, k.text("Assista em", 26, Kit.MUTED, k.b5), 0);
            for (int i = 0; i < Math.min(4, f.provs.size()); i++) k.add(pv, cards.provider(f.provs.get(i), 56), 20);
            k.add(pv, k.text("Fonte: JustWatch", 22, Kit.MUTED, k.b5), 20);
        } else k.add(pv, k.text(f.failed ? "Não deu para buscar onde assistir agora." : a.inCinema(t) ? "Em cartaz nos cinemas."
                : "Não está em streaming por assinatura no Brasil.", 26, Kit.MUTED, k.b5), 0);

        LinearLayout bt = k.hbox();
        boolean rtv = a.installed(MainActivity.RTV);
        if (rtv) k.add(bt, cards.button("play", "Abrir no RTV", "b:rtv", () -> a.openInRtv(t)), 0);
        Set<String> used = new HashSet<>();
        if (f != null) for (Data.Provider p : f.provs) {
            final MainActivity.App ap = a.appFor(p);
            if (ap == null || used.size() >= 2 || !used.add(ap.pkg)) continue;
            k.add(bt, cards.button(bt.getChildCount() == 0 ? "play" : null, "Abrir no " + ap.label, "b:" + ap.pkg, () -> { a.closeAll(); a.launch(ap); }), bt.getChildCount() > 0 ? 20 : 0);
        }
        if (f != null && f.trailer != null)
            k.add(bt, cards.button(bt.getChildCount() == 0 ? "play" : "tv", "Trailer", "b:tr", () -> a.openTrailer(f.trailer)), bt.getChildCount() > 0 ? 20 : 0);
        k.add(bt, cards.listButton(t), bt.getChildCount() > 0 ? 20 : 0);
        k.add(bt, backButton(), 20);
        k.add(b, bt, 24, -2, 68, 0);
        if (rtv && !a.rtvDirect()) k.add(b, k.text(MainActivity.rtvHint(t), 24, Kit.MUTED, k.b5), 16);

        if (f != null && !f.cast.isEmpty()) {
            LinearLayout cs = k.add(b, k.hbox(), 24, -2, 66, 0);
            for (int i = 0; i < Math.min(5, f.cast.size()); i++) {
                Data.Person p = f.cast.get(i);
                FrameLayout ph = new FrameLayout(a);
                ph.setBackground(k.round(0xFF263145, 33));
                ph.setClipToOutline(true);
                TextView in = k.text(p.name.substring(0, 1), 34, Kit.TEXT, k.c6);
                in.setGravity(Gravity.CENTER);
                ph.addView(in, new FrameLayout.LayoutParams(-1, -1));
                if (p.photo != null) {
                    ImageView iv = k.image(ImageView.ScaleType.CENTER_CROP);
                    ph.addView(iv, new FrameLayout.LayoutParams(-1, k.px(99)));   // o rosto fica na parte de cima
                    Img.load(iv, Data.IMG + "w185" + p.photo, k.px(66), k.px(99), false);
                }
                k.add(cs, ph, i > 0 ? 34 : 0, 66, 66, 0);
                LinearLayout n = k.add(cs, k.vbox(), 14);
                k.add(n, Kit.lines(k.text(p.name, 24, Kit.TEXT, k.b6), 1), 0);
                if (!p.role.isEmpty()) {
                    TextView r = Kit.lines(k.text(p.role, 22, Kit.MUTED, k.b5), 1);
                    r.setMaxWidth(k.px(200));
                    k.add(n, r, 0);
                }
            }
        }
        tx.addView(b, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));

        foot.removeAllViews();
        similar = null;
        if (f != null && !f.similar.isEmpty()) {
            k.at(foot, k.text("Você também pode gostar", 36, Kit.TEXT, k.c6), 96, 0, -2, -2);
            similar = new Strip(a, false, k.px(26));
            for (final Data.Title s : f.similar) {
                Card c = new Card(k, Card.RING, 14);
                c.key = "s:" + s.key();
                c.act = () -> new Detail(a, s).show();
                FrameLayout sb = c.body(326, 184);
                ImageView iv = k.image(ImageView.ScaleType.CENTER_CROP);
                sb.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                Img.load(iv, Data.IMG + (s.backdrop != null ? "w780" + s.backdrop : "w342" + s.poster), k.px(326), k.px(184), false);
                sb.addView(k.fill(new Kit.Grad(270, new int[]{0xD9000000, Color.TRANSPARENT}, new float[]{0, .62f})), new FrameLayout.LayoutParams(-1, -1));
                TextView n = Kit.lines(k.text(s.title, 32, Kit.TEXT, k.c6), 2);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.px(294), -2, Gravity.BOTTOM);
                lp.setMargins(k.px(18), 0, 0, k.px(12));
                sb.addView(n, lp);
                similar.addView(c);
            }
            k.at(foot, similar, 96, 62, -2, -2);
        }
        Card c = byKey(keep);
        if (c == null) for (int i = 0; i < bt.getChildCount() && c == null; i++) c = (Card) bt.getChildAt(i);
        if (first || !top) { if (top) focus(c); else last = c; }
        else { a.cur = null; focus(c); }
    }

    @Override boolean onKey(int code) { moved = true; return false; }
    @Override void onFocus(Card c) {
        if (similar == null || c.getParent() != similar) return;
        if (c.getWidth() == 0) similar.sync();
        int x = c.getLeft(), w = c.getWidth(), view = k.px(1920 - 192);
        if (x - slid + w > view) slid = x + w - view;
        if (x - slid < 0) slid = Math.max(0, x);
        similar.animate().translationX(-slid).setDuration(240).start();
    }
}
