package com.lumen.play.design;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

/**
 * Arte gerada por código para os dados de exemplo (0 KB de imagens no APK): fundos de destaque,
 * pôsteres 2:3 e logotipos de canais. Determinística pelo "seed". Quando a API estiver conectada,
 * as capas reais entram no lugar e esta classe vira só o placeholder enquanto a imagem carrega.
 */
public final class Art extends Drawable {
    public static final int BACKDROP = 0, POSTER = 1, LOGO = 2, STILL = 3;

    /** Paletas escuras e saturadas na medida (estilo key art de streaming). {fundo A, fundo B, luz 1, luz 2}. */
    private static final int[][] PALETTES = {
        {0xFF0B1426, 0xFF1B0F2E, 0xFF2F6BFF, 0xFFB24BFF},
        {0xFF1A0B0B, 0xFF2B1407, 0xFFFF5A36, 0xFFFFB03A},
        {0xFF06171A, 0xFF0B2620, 0xFF19C6B4, 0xFF5BE38A},
        {0xFF14101F, 0xFF2A0F22, 0xFFFF3D7F, 0xFF7A5CFF},
        {0xFF0F1115, 0xFF1D232D, 0xFF9DB4D6, 0xFFE7D2B0},
        {0xFF160F07, 0xFF241A0B, 0xFFE8A33D, 0xFFFF6B3D},
        {0xFF071019, 0xFF0D1F33, 0xFF41C3FF, 0xFF3D7BFF},
        {0xFF120B18, 0xFF1F1230, 0xFFE05CFF, 0xFFFF7AA8},
    };

    private final int kind;
    private final int[] pal;
    private final long seed;
    private final String title;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private StaticLayout layout;
    private int layoutW = -1;

    public Art(int kind, long seed, String title) {
        this.kind = kind;
        this.seed = seed;
        this.title = title;
        this.pal = PALETTES[(int) Math.floorMod(seed, (long) PALETTES.length)];
    }

    /** Cor dominante para a iluminação ambiente da tela. */
    public int ambient() { return pal[2]; }

    private float rnd(int i) {
        long x = seed * 6364136223846793005L + i * 1442695040888963407L;
        x ^= (x >>> 33);
        x *= 0xff51afd7ed558ccdL;
        x ^= (x >>> 33);
        return (x >>> 11) / (float) (1L << 53);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        c.save();
        c.translate(b.left, b.top);
        if (kind == LOGO) {
            drawLogo(c, w, h);
            c.restore();
            return;
        }
        p.setShader(new LinearGradient(0, 0, w * 0.4f, h, pal[0], pal[1], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // Duas "luzes" suaves + um brilho de horizonte: profundidade sem imagem.
        for (int i = 0; i < 3; i++) {
            // No destaque as luzes ficam à direita (a esquerda é do texto).
            float cx = kind == BACKDROP ? w * (0.45f + 0.5f * rnd(i * 3 + 1)) : w * (0.15f + 0.7f * rnd(i * 3 + 1));
            float cy = h * (kind == BACKDROP ? 0.15f + 0.55f * rnd(i * 3 + 2) : 0.1f + 0.6f * rnd(i * 3 + 2));
            float r = Math.max(w, h) * (0.35f + 0.35f * rnd(i * 3 + 3));
            int col = i == 1 ? pal[3] : pal[2];
            int a = i == 2 ? 0x66 : (kind == BACKDROP ? 0xD9 : 0xA6);
            p.setShader(new RadialGradient(cx, cy, r, (a << 24) | (col & 0xFFFFFF), col & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }
        // Arco de "planeta"/horizonte em parte das artes: o topo do arco fica entre 58% e 78% da altura.
        if (rnd(20) > 0.45f) {
            float r = Math.max(w, h) * (0.9f + 0.5f * rnd(22));
            float cy = h * (0.58f + 0.2f * rnd(21)) + r;
            p.setShader(new RadialGradient(w * (0.3f + 0.4f * rnd(23)), cy, r,
                    new int[] {0xFF000000, 0xEE000000, 0x00000000, 0x00000000},
                    new float[] {0f, 0.93f, 0.95f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.5f, w / 400f));
            p.setColor(Color.argb(150, Color.red(pal[2]), Color.green(pal[2]), Color.blue(pal[2])));
            c.drawCircle(w * (0.3f + 0.4f * rnd(23)), cy, r * 0.94f, p);
            p.setStyle(Paint.Style.FILL);
        }
        p.setShader(null);
        if (kind == POSTER && title != null) drawPosterTitle(c, w, h);
        c.restore();
    }

    private void drawPosterTitle(Canvas c, int w, int h) {
        p.setShader(new LinearGradient(0, h * 0.45f, 0, h, 0x00000000, 0xCC000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        int tw = (int) (w * 0.84f);
        if (layout == null || layoutW != tw) {
            tp.setColor(0xFFFFFFFF);
            tp.setTypeface(Theme.HEAVY);
            tp.setLetterSpacing(-0.02f);
            String t = title.toUpperCase(java.util.Locale.ROOT).trim();
            // Sem quebrar palavra no meio: diminui a letra até a palavra mais longa caber na largura e o título
            // inteiro caber em até 4 linhas na metade de baixo da capa, centralizado e com as linhas equilibradas.
            float size = w * 0.135f, min = w * 0.06f;
            String[] words = t.split("\\s+");
            while (true) {
                tp.setTextSize(size);
                float longest = 0;
                for (String wd : words) longest = Math.max(longest, tp.measureText(wd));
                StaticLayout l = build(t, tw);
                boolean cut = l.getLineCount() > 0 && l.getEllipsisCount(l.getLineCount() - 1) > 0;
                if ((longest <= tw && !cut && l.getHeight() <= h * 0.5f) || size <= min) {
                    layout = l;
                    break;
                }
                size *= 0.92f;
            }
            layoutW = tw;
        }
        c.save();
        c.translate((w - tw) / 2f, h - layout.getHeight() - h * 0.07f);
        layout.draw(c);
        c.restore();
    }

    private StaticLayout build(String t, int tw) {
        StaticLayout.Builder b = StaticLayout.Builder.obtain(t, 0, t.length(), tp, tw)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 0.92f).setIncludePad(false)
                .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .setMaxLines(4).setEllipsize(android.text.TextUtils.TruncateAt.END);
        return b.build();
    }

    /** Logotipo de exemplo: wordmark limpo sobre o card, com a cor da "marca" no detalhe. */
    private void drawLogo(Canvas c, int w, int h) {
        String t = title == null ? "" : title;
        tp.setTypeface(Theme.HEAVY);
        tp.setColor(0xFFFFFFFF);
        tp.setLetterSpacing(-0.03f);
        tp.setTextSize(h * 0.26f);
        float tw = tp.measureText(t);
        float max = w * 0.78f;
        if (tw > max) {
            tp.setTextSize(tp.getTextSize() * max / tw);
            tw = max;
        }
        float bh = tp.getTextSize() * 0.18f;
        float y = h / 2f + tp.getTextSize() * 0.33f;
        c.drawText(t, (w - tw) / 2f, y, tp);
        p.setShader(new LinearGradient((w - tw) / 2f, 0, (w + tw) / 2f, 0, pal[2], pal[3], Shader.TileMode.CLAMP));
        c.drawRoundRect((w - tw) / 2f, y + bh, (w - tw) / 2f + tw * 0.42f, y + bh * 2f, bh / 2, bh / 2, p);
        p.setShader(null);
    }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return kind == LOGO ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE; }
}
