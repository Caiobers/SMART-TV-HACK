package com.lumen.play.design;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;

/**
 * Campo "Buscar em <categoria>" em cima dos títulos/canais. Filtra enquanto digita (com uma pausa curta,
 * para não consultar o banco a cada letra). ↓ ou OK no teclado levam o foco para a lista.
 */
public final class TitleSearch extends GlassField {
    public interface Listener { void changed(String query); }

    private final View target;
    private final Listener listener;
    private boolean silent;
    private final Runnable fire;

    public TitleSearch(Context c, View target, Listener l) { this(c, target, l, true); }

    /** lupa = recolhe para uma lupa sem foco; false = campo sempre aberto. */
    public TitleSearch(Context c, View target, Listener l, boolean lupa) {
        super(c, "Buscar títulos", false);
        this.target = target;
        this.listener = l;
        fire = () -> listener.changed(value());
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Theme.T_BODY);
        setPadding(Theme.dp(16), Theme.dp(10), Theme.dp(16), Theme.dp(10));
        if (lupa) compact();
        else {
            NavBar.Lens icon = new NavBar.Lens();
            icon.setColor(Theme.TEXT3);
            icon.setBounds(0, 0, Theme.dp(15), Theme.dp(15));
            setCompoundDrawables(icon, null, null, null);
            setCompoundDrawablePadding(Theme.dp(10));
        }
        setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) {}
            @Override
            public void afterTextChanged(Editable e) {
                if (silent) return;
                removeCallbacks(fire);
                postDelayed(fire, 300);
            }
        });
        setOnEditorActionListener((v, action, e) -> {
            removeCallbacks(fire);
            fire.run();
            target.requestFocus();
            return true;
        });
        setOnKeyListener((v, code, e) -> {
            if (code == KeyEvent.KEYCODE_DPAD_DOWN && e.getAction() == KeyEvent.ACTION_DOWN) {
                target.requestFocus();
                return true;
            }
            return false;
        });
    }

    /** "Buscar em Ação". */
    public void setScope(String name) { setSearchHint(name == null || name.isEmpty() ? "Buscar títulos" : "Buscar em " + name); }

    /** Apaga o texto sem disparar a busca. true se havia texto. */
    public boolean clearSilently() {
        if (value().isEmpty()) return false;
        silent = true;
        setText("");
        silent = false;
        removeCallbacks(fire);
        return true;
    }
}
