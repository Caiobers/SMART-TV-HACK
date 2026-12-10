package com.lumen.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Fundo "Aurora / Mesh Gradient" animado, com cores vivas sobre base escura, e leve.
 *
 * - Cada mancha é um RadialGradient criado UMA vez (em onSizeChanged); por quadro só muda a matriz local
 *   do shader e o círculo desenhado. Nada de blur, bitmap ou alocação por quadro: tudo na GPU.
 * - Ciclo completo de 30 s; as frequências são inteiras, então o laço fecha sem "pulo".
 * - Redesenha no máximo ~24 vezes por segundo (o movimento é lento; mais que isso só gastaria GPU).
 * - start()/stop() acompanham onResume/onPause da tela inicial (e a gaveta aberta).
 */
final class AuroraView extends View {
    static final int BASE = 0xFF06080E;
    /** 60 s: as manchas fazem 2 voltas (30 s cada) e o brilho faz 1 vai-e-volta, vivo -> escuro -> vivo. */
    private static final long CYCLE_MS = 60_000L;
    private static final long FRAME_MS = 42L; // ~24 fps

    /** {x, y, raio(fração do maior lado), amplitudeX, amplitudeY, freqX, freqY, freqPulso, fase} */
    private static final float[][] BLOBS = {
        {0.22f, 0.28f, 0.62f, 0.10f, 0.08f, 1, 1, 2, 0.00f},
        {0.78f, 0.70f, 0.66f, 0.09f, 0.10f, 1, 2, 1, 0.33f},
        {0.62f, 0.18f, 0.48f, 0.12f, 0.06f, 2, 1, 1, 0.58f},
        {0.30f, 0.86f, 0.55f, 0.08f, 0.07f, 1, 1, 2, 0.81f},
        {0.92f, 0.22f, 0.44f, 0.07f, 0.09f, 2, 1, 1, 0.12f},
    };
    /** Aurora viva: verde-esmeralda, violeta, ciano, azul-royal e magenta. */
    private static final int[] COLORS = {0xFF10B981, 0xFF7C3AED, 0xFF06A6D4, 0xFF2547D0, 0xFFD0307E};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Matrix m = new Matrix();
    private final RadialGradient[] shaders = new RadialGradient[BLOBS.length];
    private final float[] radius = new float[BLOBS.length];
    private Shader vignette, bottom;
    private ValueAnimator anim;
    private float t;
    private long lastFrame;

    AuroraView(Context c) {
        super(c);
        setWillNotDraw(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w <= 0 || h <= 0) return;
        float big = Math.max(w, h);
        for (int i = 0; i < BLOBS.length; i++) {
            radius[i] = BLOBS[i][2] * big;
            int col = COLORS[i], rgb = col & 0x00FFFFFF;
            // Centro em (0,0): a posição entra pela matriz local a cada quadro.
            shaders[i] = new RadialGradient(0, 0, radius[i],
                    new int[]{0xE6000000 | rgb, 0xA6000000 | rgb, 0x40000000 | rgb, rgb},
                    new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP);
        }
        // Scrim para legibilidade: vinheta nas bordas + escurecimento suave embaixo (onde fica a prateleira).
        vignette = new RadialGradient(w / 2f, h * 0.42f, (float) Math.hypot(w, h) * 0.62f,
                new int[]{0x00000000, 0x00000000, 0x66000000}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        bottom = new LinearGradient(0, h * 0.5f, 0, h, 0x00000000, 0x80000000, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawColor(BASE);
        double tau = Math.PI * 2;
        for (int i = 0; i < BLOBS.length; i++) {
            RadialGradient s = shaders[i];
            if (s == null) continue;
            float[] b = BLOBS[i];
            float ph = b[8];
            float tm = t * 2f; // movimento no mesmo ritmo de antes (30 s por volta)
            float cx = w * (b[0] + b[3] * (float) Math.sin(tau * (tm * b[5] + ph)));
            float cy = h * (b[1] + b[4] * (float) Math.cos(tau * (tm * b[6] + ph)));
            float sc = 1f + 0.10f * (float) Math.sin(tau * (tm * b[7] + ph * 1.7f));
            m.setScale(sc, sc);
            m.postTranslate(cx, cy);
            s.setLocalMatrix(m);
            paint.setShader(s);
            c.drawCircle(cx, cy, radius[i] * sc, paint);
        }
        paint.setShader(vignette);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(bottom);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        // Intercala cores vivas e escuras: escurece devagar até um tom profundo e volta (suave, sem degrau).
        float dark = 0.5f - 0.5f * (float) Math.cos(tau * t); // 0 = vivo, 1 = escuro
        dark = dark * dark * (3f - 2f * dark);
        int a = 0x14 + Math.round(dark * (0xB4 - 0x14));
        c.drawColor(a << 24); // no vivo, scrim bem leve; no escuro, só um brilho fundo das cores
    }

    void start() {
        if (getVisibility() != VISIBLE) return;
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(CYCLE_MS);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                long now = SystemClock.uptimeMillis();
                if (now - lastFrame < FRAME_MS) return;
                lastFrame = now;
                t = (Float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        } else if (anim.isPaused()) {
            anim.resume();
        } else if (!anim.isStarted()) {
            anim.start();
        }
    }

    void stop() {
        if (anim != null && anim.isRunning()) anim.pause();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        anim = null;
        super.onDetachedFromWindow();
    }
}
