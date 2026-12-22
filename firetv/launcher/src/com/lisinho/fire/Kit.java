package com.lisinho.fire;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Peças do visual: medidas, cores, fontes e ícones. As medidas são as mesmas da LG (tela de 1920 px de largura)
 * e são convertidas para a tela real, então os dois apps ficam iguais. Nada de letra menor que 22.
 */
final class Kit {
    static final int INK = 0xFF0B0F17, TEXT = 0xFFF4F6F9, SOFT = 0xFFD6DCE6, MUTED = 0xFFA9B2C1;
    static final int GOLD = 0xFFFFCF4D, LIVE = 0xFFE5383B, TILE = 0xFF1C2433, BTN = 0x26FFFFFF, SKY = 0xFF6FD0FA;

    final Activity c;
    final float u;
    /** Barlow (texto) e Barlow Condensed (títulos e números). */
    final Typeface b5, b6, c5, c6, c7;

    Kit(Activity a) {
        c = a;
        u = a.getResources().getDisplayMetrics().widthPixels / 1920f;
        b5 = font("Barlow-Medium");
        b6 = font("Barlow-SemiBold");
        c5 = font("BarlowCondensed-Medium");
        c6 = font("BarlowCondensed-SemiBold");
        c7 = font("BarlowCondensed-Bold");
    }

    /** As fontes ficam soltas em assets/: no Windows, o aapt2 grava subpastas com a barra errada. */
    private Typeface font(String name) {
        try { return Typeface.createFromAsset(c.getAssets(), name + ".ttf"); }
        catch (Exception e) { return Typeface.DEFAULT_BOLD; }
    }

    int px(float v) { return Math.round(v * u); }
    /** Medida para LayoutParams: -1 e -2 (encher/caber) passam direto. */
    int dim(float v) { return v == -1 || v == -2 ? (int) v : px(v); }

    // ------------------------------------------------------------ texto

    TextView text(CharSequence s, float size, int color, Typeface f) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setTypeface(f);
        t.setIncludeFontPadding(false);
        t.setText(s);
        return t;
    }

    static TextView lines(TextView t, int n) {
        if (n == 1) t.setSingleLine(true); else t.setMaxLines(n);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    TextView shadow(TextView t) { t.setShadowLayer(px(12), 0, px(2), 0xB0000000); return t; }

    /** Etiqueta com fundo arredondado ("Nos cinemas", "4º quarto 5:12"). */
    TextView pill(String s, float size, int bg) {
        TextView t = text(s, size, TEXT, b6);
        t.setSingleLine(true);
        t.setBackground(round(bg, 8));
        t.setPadding(px(14), px(5), px(14), px(6));
        return t;
    }
    TextView g1() {
        TextView t = pill("g1", 24, 0xFFC4170C);
        t.setPadding(px(10), px(1), px(10), px(4));
        return t;
    }

    // ------------------------------------------------------------ desenhos

    GradientDrawable round(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(r));
        return d;
    }

    Drawable draw(String name) {
        int id = c.getResources().getIdentifier(name, "drawable", c.getPackageName());
        return id == 0 ? null : c.getResources().getDrawable(id, c.getTheme());
    }

    /** Ícone da interface (res/drawable/i_*.xml), pintado na cor pedida. */
    ImageView icon(String name, float size, int color) {
        ImageView v = new ImageView(c);
        Drawable d = draw("i_" + name);
        v.setImageDrawable(d == null ? null : d.mutate());
        v.setTag(color);
        v.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        v.setLayoutParams(new LinearLayout.LayoutParams(px(size), px(size)));
        return v;
    }

    /** Ícone colorido do clima (res/drawable/w_*.xml). */
    ImageView wicon(String name, float size) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(draw(name));
        v.setLayoutParams(new LinearLayout.LayoutParams(px(size), px(size)));
        return v;
    }

    ImageView image(ImageView.ScaleType st) {
        ImageView v = new ImageView(c);
        v.setScaleType(st);
        return v;
    }

    /** Imagem com cantos arredondados. */
    ImageView rounded(String url, float w, float h, float r) {
        ImageView v = image(ImageView.ScaleType.CENTER_CROP);
        v.setBackground(round(TILE, r));
        v.setClipToOutline(true);
        Img.load(v, url, px(w), px(h), false);
        v.setLayoutParams(new LinearLayout.LayoutParams(px(w), px(h)));
        return v;
    }

    // ------------------------------------------------------------ caixas

    LinearLayout hbox() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        return l;
    }
    LinearLayout vbox() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        return l;
    }
    FrameLayout frame() {
        FrameLayout f = new FrameLayout(c);
        f.setClipChildren(false);
        f.setClipToPadding(false);
        return f;
    }
    View fill(Drawable d) { View v = new View(c); v.setBackground(d); return v; }

    /** Põe v em um lugar fixo da tela. */
    <T extends View> T at(ViewGroup p, T v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dim(w), dim(h));
        lp.leftMargin = px(x);
        lp.topMargin = px(y);
        p.addView(v, lp);
        return v;
    }
    <T extends View> T atRight(ViewGroup p, T v, float right, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dim(w), dim(h), Gravity.TOP | Gravity.END);
        lp.rightMargin = px(right);
        lp.topMargin = px(y);
        p.addView(v, lp);
        return v;
    }
    <T extends View> T atBottom(ViewGroup p, T v, float x, float bottom) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        lp.leftMargin = px(x);
        lp.bottomMargin = px(bottom);
        p.addView(v, lp);
        return v;
    }
    /** Junta v em uma caixa em linha, com margem antes (esquerda ou em cima, conforme a caixa). */
    <T extends View> T add(LinearLayout p, T v, float before) { return add(p, v, before, -2, -2, 0); }
    <T extends View> T add(LinearLayout p, T v, float before, float w, float h, float weight) {
        ViewGroup.LayoutParams had = v.getLayoutParams();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                w == -2 && had != null ? had.width : dim(w), h == -2 && had != null ? had.height : dim(h), weight);
        if (p.getOrientation() == LinearLayout.VERTICAL) lp.topMargin = px(before); else lp.leftMargin = px(before);
        p.addView(v, lp);
        return v;
    }

    // ------------------------------------------------------------ fundos em degradê

    /** Degradê com pontos de parada; ang: 0 = esquerda para a direita, 90 = de cima para baixo, outros em graus. */
    static final class Grad extends Drawable {
        final int[] colors;
        final float[] stops;
        final double ang;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

        Grad(double ang, int[] colors, float[] stops) { this.ang = ang; this.colors = colors; this.stops = stops; }

        @Override protected void onBoundsChange(Rect b) {
            double a = Math.toRadians(ang), dx = Math.cos(a), dy = Math.sin(a);
            double len = Math.abs(b.width() * dx) + Math.abs(b.height() * dy);
            float cx = b.exactCenterX(), cy = b.exactCenterY(), hx = (float) (dx * len / 2), hy = (float) (dy * len / 2);
            p.setShader(new LinearGradient(cx - hx, cy - hy, cx + hx, cy + hy, colors, stops, Shader.TileMode.CLAMP));
        }
        @Override public void draw(Canvas c) { c.drawRect(getBounds(), p); }
        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Várias sombras em uma imagem pequena só: na tela cheia custa uma camada em vez de três. */
    Drawable shade(Drawable... layers) {
        Bitmap b = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        for (Drawable d : layers) { d.setBounds(0, 0, 480, 270); d.draw(g); }
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
        d.setFilterBitmap(true);
        d.setGravity(Gravity.FILL);
        return d;
    }

    static Drawable night() { return new Grad(110, new int[]{0xFF1D3354, 0xFF111A2B, INK}, new float[]{0, .42f, .78f}); }
}
