package com.lisinho.fire;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Tudo que recebe foco. O foco tem um só visual: anel branco afastado do item (nos ajustes, a linha fica branca). */
final class Card extends FrameLayout {
    static final int RING = 0, BUTTON = 1, LINE = 2;

    final Kit k;
    final int style;
    float radius;
    String key = "";
    Object info;
    Runnable act, hold, onMark, onUnmark;
    boolean marked;
    int markColor = 0xFFFFFFFF;   // fundo com foco
    int color;                 // fundo sem foco (botões e linhas)
    View ringOn;               // o anel em volta só desta parte (ex.: a foto da notícia)
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Card(Kit k, int style, float radius) {
        super(k.c);
        this.k = k;
        this.style = style;
        this.radius = radius;
        color = style == BUTTON ? Kit.BTN : 0;
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        setFocusable(true);
        setClickable(true);
        if (android.os.Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false);
        if (style != RING) setBackground(k.round(color, radius));
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(k.px(5));
        setOnClickListener(v -> { if (act != null) act.run(); });
        setOnLongClickListener(v -> { if (hold == null) return false; hold.run(); return true; });
    }

    /** Quadro interno com cantos arredondados (o anel fica de fora, sem ser cortado). */
    FrameLayout body(float w, float h) {
        FrameLayout f = new FrameLayout(k.c);
        f.setBackground(k.round(Kit.TILE, radius));
        f.setClipToOutline(true);
        addView(f, new FrameLayout.LayoutParams(k.px(w), k.px(h)));
        return f;
    }

    void mark(boolean on) {
        marked = on;
        if (style != RING) {
            ((GradientDrawable) getBackground()).setColor(on ? markColor : color);
            paint(this, on);
        }
        if (style != LINE && ringOn == null) animate().scaleX(on ? 1.03f : 1f).scaleY(on ? 1.03f : 1f).setDuration(140).start();
        setTranslationZ(on ? 1 : 0);
        Runnable x = on ? onMark : onUnmark;
        if (x != null) x.run();
        invalidate();
    }

    static final int R_COLOR = 0x7f0f0002;
    /** Letras e ícones escuros sobre o fundo branco do foco; guarda a cor para devolver depois. */
    private static void paint(ViewGroup g, boolean on) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof TextView) {
                TextView t = (TextView) v;
                if (v.getTag(R_COLOR) == null) v.setTag(R_COLOR, t.getCurrentTextColor());
                int c = (Integer) v.getTag(R_COLOR);
                t.setTextColor(on ? (c == Kit.MUTED ? 0xFF3C4657 : (c & 0xFF000000) | (Kit.INK & 0xFFFFFF)) : c);
            } else if (v instanceof ImageView && ((ImageView) v).getColorFilter() != null) {
                if (v.getTag(R_COLOR) == null) v.setTag(R_COLOR, tint(v));
                ((ImageView) v).setColorFilter(on ? Kit.INK : (Integer) v.getTag(R_COLOR), PorterDuff.Mode.SRC_IN);
            } else if (v instanceof ViewGroup) paint((ViewGroup) v, on);
        }
    }
    private static int tint(View v) { return v.getTag() instanceof Integer ? (Integer) v.getTag() : Kit.TEXT; }

    @Override protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (!marked || style == LINE) return;
        if (ringOn != null) {
            float x = 0, y = 0;
            for (View v = ringOn; v != this; v = (View) v.getParent()) { x += v.getLeft(); y += v.getTop(); }
            r.set(x, y, x + ringOn.getWidth(), y + ringOn.getHeight());
        } else r.set(0, 0, getWidth(), getHeight());
        float g = k.px(5), rad = k.px(radius);
        r.inset(-g / 2, -g / 2);
        pen.setColor(Kit.INK);
        c.drawRoundRect(r, rad + g / 2, rad + g / 2, pen);
        r.inset(-g, -g);
        pen.setColor(0xFFFFFFFF);
        c.drawRoundRect(r, rad + g * 1.5f, rad + g * 1.5f, pen);
    }
}
