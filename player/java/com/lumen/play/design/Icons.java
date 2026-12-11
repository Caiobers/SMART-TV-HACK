package com.lumen.play.design;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * Ícones vetoriais desenhados em código (caminhos SVG em grade 24×24, Material Icons, Apache 2.0).
 * Sem recursos XML: o APK fica menor e os ícones pegam a cor do texto do botão (setTint).
 */
public final class Icons {
    private Icons() {}

    public static final String MIC = "M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3C10.34,2 9,3.34 9,5v6c0,1.66 1.34,3 3,3z"
            + "M17.3,11c0,3 -2.54,5.1 -5.3,5.1C9.24,16.1 6.7,14 6.7,11L5,11c0,3.41 2.72,6.23 6,6.72L11,21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z";
    public static final String NEXT = "M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z";
    public static final String PLAY = "M8,5v14l11,-7z";
    public static final String ADD = "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z";
    public static final String CHECK = "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z";
    public static final String LIKE = "M1,21h4V9H1v12zM23,10c0,-1.1 -0.9,-2 -2,-2h-6.31l0.95,-4.57 0.03,-0.32c0,-0.41 -0.17,-0.79 -0.44,-1.06"
            + "L14.17,1 7.59,7.59C7.22,7.95 7,8.45 7,9v10c0,1.1 0.9,2 2,2h9c0.83,0 1.54,-0.5 1.84,-1.22l3.02,-7.05"
            + "c0.09,-0.23 0.14,-0.47 0.14,-0.73v-2z";
    /** Não gostei: o mesmo polegar, virado de cabeça para baixo. */
    public static final String DISLIKE = "flip:" + LIKE;

    public static Drawable get(String svg) {
        if (svg.startsWith("flip:")) {
            Path p = parse(svg.substring(5));
            Matrix m = new Matrix();
            m.setScale(1, -1, 12, 12);
            p.transform(m);
            return new PathDrawable(p);
        }
        return new PathDrawable(parse(svg));
    }

    /** Lê M/L/H/V/C/Z (maiúsculas absolutas, minúsculas relativas); números seguidos repetem o comando. */
    static Path parse(String d) {
        Path p = new Path();
        float x = 0, y = 0, sx = 0, sy = 0;
        int i = 0, n = d.length();
        char cmd = 'M';
        float[] a = new float[6];
        while (i < n) {
            char ch = d.charAt(i);
            if (Character.isLetter(ch)) {
                cmd = ch;
                i++;
                if (cmd == 'z' || cmd == 'Z') {
                    p.close();
                    x = sx;
                    y = sy;
                }
                continue;
            }
            if (ch == ',' || ch == ' ') {
                i++;
                continue;
            }
            int need;
            switch (Character.toUpperCase(cmd)) {
                case 'H': case 'V': need = 1; break;
                case 'C': need = 6; break;
                default: need = 2;
            }
            for (int k = 0; k < need; k++) {
                while (i < n && (d.charAt(i) == ',' || d.charAt(i) == ' ')) i++;
                int st = i;
                if (i < n && (d.charAt(i) == '-' || d.charAt(i) == '+')) i++;
                boolean dot = false;
                while (i < n) {
                    char c = d.charAt(i);
                    if (Character.isDigit(c)) i++;
                    else if (c == '.' && !dot) { dot = true; i++; }
                    else break;
                }
                a[k] = Float.parseFloat(d.substring(st, i));
            }
            boolean rel = Character.isLowerCase(cmd);
            switch (Character.toUpperCase(cmd)) {
                case 'M':
                    x = rel ? x + a[0] : a[0];
                    y = rel ? y + a[1] : a[1];
                    p.moveTo(x, y);
                    sx = x;
                    sy = y;
                    cmd = rel ? 'l' : 'L'; // pares seguintes são linhas
                    break;
                case 'L':
                    x = rel ? x + a[0] : a[0];
                    y = rel ? y + a[1] : a[1];
                    p.lineTo(x, y);
                    break;
                case 'H':
                    x = rel ? x + a[0] : a[0];
                    p.lineTo(x, y);
                    break;
                case 'V':
                    y = rel ? y + a[0] : a[0];
                    p.lineTo(x, y);
                    break;
                case 'C':
                    float ox = rel ? x : 0, oy = rel ? y : 0;
                    p.cubicTo(ox + a[0], oy + a[1], ox + a[2], oy + a[3], ox + a[4], oy + a[5]);
                    x = ox + a[4];
                    y = oy + a[5];
                    break;
                default:
                    i++;
            }
        }
        return p;
    }

    static final class PathDrawable extends Drawable {
        private final Path src, scaled = new Path();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix m = new Matrix();

        PathDrawable(Path p) {
            src = p;
            paint.setColor(0xFFFFFFFF);
        }

        @Override
        protected void onBoundsChange(Rect b) {
            m.setScale(b.width() / 24f, b.height() / 24f);
            m.postTranslate(b.left, b.top);
            src.transform(m, scaled);
        }

        @Override public void draw(Canvas c) { c.drawPath(scaled, paint); }

        @Override
        public void setTintList(ColorStateList t) {
            if (t != null) paint.setColor(t.getDefaultColor());
            invalidateSelf();
        }

        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public int getIntrinsicWidth() { return -1; }
        @Override public int getIntrinsicHeight() { return -1; }
    }
}
