package com.lumen.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;

/** Contêineres de navegação por D-pad. */
final class Rows {
    private Rows() {}

    /** Fileira horizontal que lembra o último item focado ao entrar de cima/baixo (como no tvOS). */
    static final class FocusRow extends LinearLayout {
        private View last;

        FocusRow(Context c, int marginDp) {
            super(c);
            setOrientation(HORIZONTAL);
            setClipChildren(false);
            setClipToPadding(false);
            setPadding(Ui.dp(marginDp), Ui.dp(24), Ui.dp(marginDp), Ui.dp(24));
        }

        @Override
        public void requestChildFocus(View child, View focused) {
            super.requestChildFocus(child, focused);
            last = child;
        }

        @Override
        public void addFocusables(ArrayList<View> views, int direction, int mode) {
            if (!hasFocus() && (direction == FOCUS_UP || direction == FOCUS_DOWN)
                    && last != null && last.getParent() == this && last.getVisibility() == VISIBLE) {
                int before = views.size();
                last.addFocusables(views, direction, mode);
                if (views.size() > before) return;
            }
            super.addFocusables(views, direction, mode);
        }
    }

    /**
     * Rolagem horizontal suave que mantém o item focado afastado da borda (keyline).
     * A navegação em si fica com o FocusFinder do sistema (resposta imediata às setas).
     */
    static final class Rail extends HorizontalScrollView {
        private final int keyline;

        Rail(Context c) {
            super(c);
            keyline = Ui.dp(64);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setClipChildren(false);
            setClipToPadding(false);
            setFocusable(false);
        }

        @Override public boolean executeKeyEvent(KeyEvent e) { return false; }

        @Override protected int computeScrollDeltaToGetChildRectOnScreen(Rect r) { return 0; }

        @Override
        public void requestChildFocus(View child, View focused) {
            super.requestChildFocus(child, focused);
            int w = getWidth();
            if (focused == null || w == 0 || getChildCount() == 0) return;
            Rect r = new Rect();
            focused.getDrawingRect(r);
            offsetDescendantRectToMyCoords(focused, r);
            int sx = getScrollX(), target = sx;
            if (r.left - keyline < sx) target = r.left - keyline;
            else if (r.right + keyline > sx + w) target = r.right + keyline - w;
            int max = Math.max(0, getChildAt(0).getWidth() - w);
            target = Math.max(0, Math.min(max, target));
            if (target != sx) smoothScrollTo(target, 0);
        }
    }

    /** Equivalente vertical (gaveta de apps e painel de ajustes). */
    static final class VScroll extends ScrollView {
        VScroll(Context c) {
            super(c);
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setClipChildren(false);
            setClipToPadding(false);
            setFillViewport(true);
            setFocusable(false);
        }

        @Override public boolean executeKeyEvent(KeyEvent e) { return false; }

        @Override protected int computeScrollDeltaToGetChildRectOnScreen(Rect r) { return 0; }

        @Override
        public void requestChildFocus(View child, View focused) {
            super.requestChildFocus(child, focused);
            int h = getHeight();
            if (focused == null || h == 0 || getChildCount() == 0) return;
            Rect r = new Rect();
            focused.getDrawingRect(r);
            offsetDescendantRectToMyCoords(focused, r);
            int top = Math.min(Ui.dp(110), h / 4), bottom = Math.min(Ui.dp(70), h / 5);
            int sy = getScrollY(), target = sy;
            if (r.top - top < sy) target = r.top - top;
            else if (r.bottom + bottom > sy + h) target = r.bottom + bottom - h;
            int max = Math.max(0, getChildAt(0).getHeight() - h);
            target = Math.max(0, Math.min(max, target));
            if (target != sy) smoothScrollTo(0, target);
        }
    }

    /** Barra de progresso fina na base dos cards de "Continue Assistindo". */
    static final class ProgressLine extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final float frac;

        ProgressLine(Context c, float frac) {
            super(c);
            this.frac = Math.max(0.03f, Math.min(1f, frac));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), rad = h / 2f;
            r.set(0, 0, w, h);
            p.setColor(0x4DFFFFFF);
            c.drawRoundRect(r, rad, rad, p);
            r.right = w * frac;
            p.setColor(0xF2FFFFFF);
            c.drawRoundRect(r, rad, rad, p);
        }
    }
}
