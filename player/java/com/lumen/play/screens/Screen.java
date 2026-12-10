package com.lumen.play.screens;

import android.view.View;

/** Uma aba do app. As telas são Views simples (sem Fragments/AndroidX), criadas sob demanda. */
public interface Screen {
    /** O que a tela pode pedir para a Activity que a hospeda. */
    interface Host {
        void setAmbient(int color);
        void setNavHidden(boolean hidden);
        void hint(String message);
        /** Leva o foco para a barra de abas. */
        void focusNav();
    }

    View view();

    /** Onde o foco cai ao descer da barra de abas. */
    View defaultFocus();

    /** Voltar dentro da tela (ex.: rolar ao topo). true = consumido. */
    boolean onBack();

    void onShow();

    void onHide();
}
