package com.lisinho.fire;

import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Sobre e créditos: o TMDB e o JustWatch exigem este aviso de quem usa os dados deles. */
final class About extends Over {
    About(MainActivity a) { super(a); }

    @Override void build() {
        el.setBackground(Kit.night());
        k.at(el, k.text("Sobre o Lisinho", 104, Kit.TEXT, k.c7), 96, 80, -2, -2);
        k.at(el, k.text("Versão " + Updater.current(a) + " para Fire TV. Projeto aberto em github.com/littlerogger/lisinho-tv", 28, Kit.SOFT, k.b5), 96, 212, -2, -2);
        ImageView lg = k.image(ImageView.ScaleType.FIT_START);
        lg.setImageResource(a.getResources().getIdentifier("tmdb", "drawable", a.getPackageName()));
        lg.setContentDescription("TMDB");
        item(0, lg, "Este produto usa a API do TMDB, mas não é endossado nem certificado pelo TMDB. De lá vêm os filmes, as séries e as imagens.");
        item(1, name("JustWatch"), "Onde assistir: dados fornecidos pelo JustWatch, por meio do TMDB.");
        item(2, name("ESPN"), "Jogos, placares, escudos e fotos dos jogadores.");
        item(3, name("g1"), "Manchetes e fotos pelo RSS público do g1.");
        item(4, name("Open-Meteo"), "Previsão do tempo, licença CC BY 4.0.");
        item(5, name("Barlow"), "Fonte de Jeremy Tribby, licença SIL Open Font 1.1.");
        k.atBottom(el, buttons(backButton()), 96, 80);
    }
    View name(String s) { return k.text(s, 42, Kit.TEXT, k.c6); }
    void item(int i, View h, String p) {
        LinearLayout v = k.at(el, k.vbox(), i % 2 == 0 ? 96 : 1004, 300 + i / 2 * 186, 820, -2);
        k.add(v, h, 0, -2, h instanceof ImageView ? 38 : 50, 0);
        k.add(v, k.text(p, 27, Kit.SOFT, k.b5), 12);
    }
}
