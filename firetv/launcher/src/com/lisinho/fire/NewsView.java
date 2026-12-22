package com.lisinho.fire;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Notícia aberta: foto grande, resumo e QR code para ler inteira no celular. */
final class NewsView extends Over {
    int i;
    FrameLayout box;

    NewsView(MainActivity a, Data.News n) { super(a); i = Math.max(0, a.news.indexOf(n)); }

    @Override void build() {
        box = k.at(el, k.frame(), 0, 0, -1, -1);
        paint();
        k.atBottom(el, buttons(cards.button("right", "Próxima", "b:px", () -> { i++; paint(); }), backButton()), 1112, 148);
    }

    void paint() {
        box.removeAllViews();
        if (a.news.isEmpty()) return;
        Data.News n = a.news.get(i % a.news.size());
        k.at(box, cards.photo(n.img, 960, 540, 20), 96, 96, 960, 540);
        LinearLayout v = k.at(box, k.vbox(), 1112, 96, 712, -2), by = k.add(v, k.hbox(), 0);
        k.add(by, k.g1(), 0);
        k.add(by, k.text(n.by(), 26, Kit.MUTED, k.b5), 16);
        k.add(v, a.title(n.t, n.t.length() > 110 ? 54 : 66, 7), 20);
        TextView s = Kit.lines(k.text(n.s, 30, Kit.SOFT, k.b5), 6);
        s.setLineSpacing(0, 1.15f);
        k.add(v, s, 22);

        Bitmap q = Qr.bitmap(n.link, k.px(232));
        if (q == null) return;
        ImageView iv = k.image(ImageView.ScaleType.FIT_CENTER);
        BitmapDrawable d = new BitmapDrawable(a.getResources(), q);
        d.setFilterBitmap(false);
        iv.setImageDrawable(d);
        iv.setBackground(k.round(0xFFFFFFFF, 16));
        iv.setClipToOutline(true);
        k.at(box, iv, 96, 700, 232, 232);
        LinearLayout t = k.at(box, k.vbox(), 364, 750, 560, -2);
        k.add(t, k.text("Leia no celular", 42, Kit.TEXT, k.c6), 0);
        k.add(t, k.text("Aponte a câmera para o código e a notícia abre inteira no g1.", 26, Kit.SOFT, k.b5), 8);
    }
}
