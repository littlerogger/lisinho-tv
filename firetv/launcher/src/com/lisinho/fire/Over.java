package com.lisinho.fire;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** Tela por cima da inicial (detalhe, jogo, clima, notícia, ajustes). Voltar fecha e devolve o foco. */
abstract class Over {
    final MainActivity a;
    final Kit k;
    final Cards cards;
    final FrameLayout el;
    Card from;          // quem tinha o foco antes
    Card last;          // foco desta tela, para quando outra abrir por cima
    boolean closed, panel;

    Over(MainActivity a) {
        this.a = a;
        k = a.k;
        cards = a.cards;
        el = k.frame();
        el.setBackgroundColor(Kit.INK);
        el.setClickable(true);   // toque não passa para a tela de baixo
    }

    abstract void build();

    void show() {
        from = a.cur;
        if (a.cur != null) a.cur.mark(false);
        a.cur = null;
        if (!a.overs.isEmpty()) a.overs.get(a.overs.size() - 1).el.setVisibility(View.GONE);
        else if (!panel) {   // a tela de baixo some de vez: menos coisa para desenhar
            a.main.setVisibility(View.INVISIBLE);
            for (FrameLayout b : a.bg) b.setVisibility(View.INVISIBLE);
        }
        boolean first = a.overs.isEmpty();
        a.overs.add(this);
        build();
        a.overBox.addView(el, new FrameLayout.LayoutParams(-1, -1));
        if (first) { el.setAlpha(0); el.animate().alpha(1).setDuration(180).start(); }
        if (a.cur == null) { Card c = firstCard(); if (c != null) focus(c); }
    }

    Card firstCard() {
        List<Card> l = new ArrayList<>();
        MainActivity.collect(el, l);
        return l.isEmpty() ? null : l.get(0);
    }
    Card byKey(String key) {
        List<Card> l = new ArrayList<>();
        MainActivity.collect(el, l);
        return MainActivity.byKey(l, key);
    }

    void focus(Card c) {
        last = c;
        a.mark(c);
        onFocus(c);
    }
    /** Voltou a ser a tela da frente. */
    void back() {
        Card c = last != null && inside(last) ? last : firstCard();
        if (c != null) focus(c);
    }
    boolean inside(View v) {
        for (android.view.ViewParent p = v.getParent(); p != null; p = p.getParent()) if (p == el) return true;
        return false;
    }

    void onFocus(Card c) { }
    boolean onKey(int code) { return false; }
    boolean onBack() { return false; }
    void onClose() { }

    /** Fila de botões. */
    LinearLayout buttons(Card... list) {
        LinearLayout b = k.hbox();
        for (Card c : list) k.add(b, c, b.getChildCount() > 0 ? 20 : 0);
        return b;
    }
    Card backButton() { return cards.button("back", "Voltar", "b:vo", a::closeOver); }

    static void clear(ViewGroup g) { g.removeAllViews(); }
}
