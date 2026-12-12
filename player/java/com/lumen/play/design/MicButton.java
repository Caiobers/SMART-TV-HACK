package com.lumen.play.design;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

/** Botão redondo de microfone (busca por voz), igual nas buscas de Filmes, Séries e TV ao Vivo. */
public final class MicButton {
    private MicButton() {}

    public static FocusCard create(Context c, Runnable onClick) {
        FocusCard mic = new FocusCard(c, Theme.R_PILL);
        mic.setFill(0x24FFFFFF, 0xFFFFFFFF);
        View icon = new View(c);
        Drawable d = Icons.get(Icons.MIC);
        d.setTint(Theme.TEXT);
        icon.setBackground(d);
        mic.addView(icon, new FrameLayout.LayoutParams(Theme.dp(18), Theme.dp(18), Gravity.CENTER));
        mic.onFocus = (v, f) -> d.setTint(f ? Theme.ON_LIGHT : Theme.TEXT);
        mic.setContentDescription("Buscar por voz");
        mic.setOnClickListener(v -> onClick.run());
        return mic;
    }
}
