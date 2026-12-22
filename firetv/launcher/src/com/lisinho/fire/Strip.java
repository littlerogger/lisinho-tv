package com.lisinho.fire;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Fila de itens que pode passar do tamanho da tela (quem rola é a translação). cols > 0 quebra em linhas. */
final class Strip extends ViewGroup {
    final boolean vertical;
    final int gap;
    int cols, lineGap;

    Strip(Context c, boolean vertical, int gap) {
        super(c);
        this.vertical = vertical;
        this.gap = gap;
        setClipChildren(false);
        setClipToPadding(false);
    }

    @Override protected void onMeasure(int ws, int hs) {
        int w = 0, h = 0, n = 0, lw = 0, lh = 0, un = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            LayoutParams lp = v.getLayoutParams();
            v.measure(getChildMeasureSpec(un, 0, lp.width), getChildMeasureSpec(un, 0, lp.height));
            int cw = v.getMeasuredWidth(), ch = v.getMeasuredHeight();
            if (vertical) { h += (n > 0 ? gap : 0) + ch; w = Math.max(w, cw); n++; continue; }
            if (cols > 0 && n > 0 && n % cols == 0) { h += lh + lineGap; lw = 0; lh = 0; }
            lw += (lw > 0 ? gap : 0) + cw;
            lh = Math.max(lh, ch);
            w = Math.max(w, lw);
            n++;
        }
        setMeasuredDimension(w, h + lh);
    }

    @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
        int x = 0, y = 0, n = 0, lh = 0, full = b - t;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            int cw = v.getMeasuredWidth(), chh = v.getMeasuredHeight();
            if (vertical) { v.layout(0, y, cw, y + chh); y += chh + gap; continue; }
            if (cols > 0 && n > 0 && n % cols == 0) { y += lh + lineGap; x = 0; lh = 0; }
            v.layout(x, y, x + cw, y + chh);
            x += cw + gap;
            lh = Math.max(lh, chh);
            n++;
        }
    }

    @Override protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(-2, -2); }

    /** Recalcula as posições agora, sem esperar o próximo quadro (para rolar já para o lugar certo). */
    void sync() {
        int un = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        forceLayout();
        measure(un, un);
        layout(getLeft(), getTop(), getLeft() + getMeasuredWidth(), getTop() + getMeasuredHeight());
    }
}
