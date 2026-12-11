package com.lumen.play.design;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

/** Campo de texto de vidro para o controle remoto: OK abre o teclado da TV; em foco a borda acende. */
public class GlassField extends EditText {
    private final GradientDrawable bg;

    public GlassField(Context c, String hint, boolean password) {
        super(c);
        setHint(hint);
        setHintTextColor(Theme.TEXT3);
        setTextColor(Theme.TEXT);
        setTextSize(TypedValue.COMPLEX_UNIT_SP, Theme.T_BODY + 1);
        setTypeface(Theme.MED);
        setSingleLine(true);
        setPadding(Theme.dp(18), Theme.dp(13), Theme.dp(18), Theme.dp(13));
        setImeOptions(EditorInfo.IME_ACTION_NEXT | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        setInputType(password ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        setDefaultFocusHighlightEnabled(false);
        bg = Theme.glass(0x24FFFFFF, Theme.RIM, 14);
        setBackground(bg);
    }

    public String value() { return getText().toString().trim(); }

    // ---- Modo lupa: sem foco e vazio, o campo vira só uma lupa discreta; com foco ou texto, abre. ----
    private boolean compact;
    private CharSequence fullHint;
    private NavBar.Lens lens;
    private int openWidth = -1;
    private float openSize;

    /** Liga o modo lupa (campos de busca no topo das listas). */
    public void compact() {
        compact = true;
        fullHint = getHint();
        lens = new NavBar.Lens();
        int s = Theme.dp(15);
        lens.setBounds(0, 0, s, s);
        openSize = getTextSize();
        setCompoundDrawables(lens, null, null, null);
        setCompoundDrawablePadding(Theme.dp(10));
        addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence t, int a, int b, int d) {}
            @Override public void afterTextChanged(android.text.Editable e) { refresh(); }
        });
        refresh();
    }

    /** Texto de ajuda mostrado quando o campo está aberto. */
    public void setSearchHint(CharSequence h) {
        fullHint = h;
        if (!compact) setHint(h);
        else refresh();
    }

    private boolean collapsed() { return compact && !isFocused() && getText().length() == 0; }

    private void refresh() {
        if (!compact) return;
        boolean c = collapsed();
        setHint(c ? "" : fullHint);
        // Recolhida: texto minúsculo para a altura ficar só a da lupa (um botão redondo pequeno).
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, c ? Theme.dp(4) : openSize);
        int v = c ? Theme.dp(8) : Theme.dp(9);
        setPadding(c ? Theme.dp(8) : Theme.dp(14), v, c ? Theme.dp(4) : Theme.dp(14), v);
        lens.setColor(isFocused() ? Theme.TEXT : Theme.TEXT3);
        bg.setCornerRadius(Theme.dp(c ? 999 : 14));
        android.view.ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null) {
            if (lp.width != android.view.ViewGroup.LayoutParams.WRAP_CONTENT) openWidth = lp.width;
            int w = c ? android.view.ViewGroup.LayoutParams.WRAP_CONTENT : openWidth;
            if (lp.width != w) {
                lp.width = w;
                setLayoutParams(lp);
            }
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        bg.setColor(focused ? 0x3DFFFFFF : 0x24FFFFFF);
        bg.setStroke(focused ? Theme.dp(1.5f) : Theme.hairline(), focused ? Theme.RIM_FOCUS : Theme.RIM);
        if (compact) {
            if (!focused && getText().length() == 0) { bg.setColor(0x14FFFFFF); bg.setStroke(Theme.hairline(), 0x1FFFFFFF); }
            refresh();
        }
    }
}
