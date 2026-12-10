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

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        bg.setColor(focused ? 0x3DFFFFFF : 0x24FFFFFF);
        bg.setStroke(focused ? Theme.dp(1.5f) : Theme.hairline(), focused ? Theme.RIM_FOCUS : Theme.RIM);
    }
}
